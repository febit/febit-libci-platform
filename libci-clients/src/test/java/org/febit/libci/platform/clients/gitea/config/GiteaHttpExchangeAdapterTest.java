/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.clients.gitea.model.GiteaRepository;
import org.febit.libci.platform.test.support.IResponseAssert;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GiteaHttpExchangeAdapterTest {

    private final FakeAdapter delegate = new FakeAdapter();
    private final GiteaHttpExchangeAdapter adapter = GiteaHttpExchangeAdapter.wrap(delegate.asRestClientAdapter());

    private static HttpRequestValues request() {
        return HttpRequestValues.builder().setHttpMethod(HttpMethod.GET).build();
    }

    private static HttpRequestValues requestWithPagination(int page, int size) {
        return HttpRequestValues.builder()
                .setHttpMethod(HttpMethod.GET)
                .addAttribute(PaginationArgumentResolver.ATTR_PAGINATION, Pagination.of(page, size))
                .build();
    }

    private static byte[] json(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] rowsJson(int rows) {
        var names = new StringBuilder();
        for (int i = 0; i < rows; i++) {
            if (i > 0) {
                names.append(',');
            }
            names.append("{\"name\":\"a\"}");
        }
        return json("[" + names + "]");
    }

    @Test
    void okObject() {
        delegate.returns(json("{\"name\":\"x\"}"), HttpStatus.OK);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<Map<String, Object>>>() {
        });

        IResponseAssert.assertThat(response).isOk()
                .hasStatus(200)
                .hasCode("OK")
                .extractingData()
                .extracting("name").isEqualTo("x");
    }

    @Test
    void okModel() {
        delegate.returns(json("{}"), HttpStatus.OK);
        IResponse<?> response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<GiteaRepository>>() {
        });

        IResponseAssert.assertThat(response).isOk()
                .extractingData().isInstanceOf(GiteaRepository.class);
    }

    @Test
    void failedWithError() {
        delegate.returns(json("{\"message\":\"repo not found\"}"), HttpStatus.NOT_FOUND);
        IResponse<?> response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<Map<String, Object>>>() {
        });

        IResponseAssert.assertThat(response).isFailed()
                .hasStatus(404)
                .hasCode("NOT_FOUND")
                .hasMessage("repo not found");
    }

    @Test
    void failedUnknownError() {
        delegate.returns(json("{}"), HttpStatus.INTERNAL_SERVER_ERROR);
        IResponse<?> response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<Map<String, Object>>>() {
        });

        IResponseAssert.assertThat(response).isFailed()
                .hasStatus(500)
                .hasMessage("Failed with unknown error");
    }

    @Test
    void noBody2xxSynthesizedOk() {
        delegate.returns(new byte[0], HttpStatus.NO_CONTENT);
        IResponse<?> response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<Void>>() {
        });

        IResponseAssert.assertThat(response).isOk()
                .hasStatus(204)
                .hasCode("NO_CONTENT");
        assertNull(response.getData());
    }

    @Test
    void noBodyErrorSynthesizedFailed() {
        delegate.returns(new byte[0], HttpStatus.NOT_FOUND);
        IResponse<?> response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<Void>>() {
        });

        IResponseAssert.assertThat(response).isFailed()
                .hasStatus(404)
                .hasMessage("Failed with unknown error");
    }

    @Test
    void rawBodySucceedsOn2xx() {
        delegate.returns(json("file"), HttpStatus.OK);

        var body = adapter.exchangeForBody(request(), new ParameterizedTypeReference<byte[]>() {
        });

        assertArrayEquals(json("file"), body);
    }

    /**
     * Raw bodies carry no envelope: a failure must surface as an exception, not as the upstream error page handed
     * back as if it were the requested file.
     */
    @Test
    void rawBodyFailsOnErrorStatus() {
        delegate.returns(json("<html>not found</html>"), HttpStatus.NOT_FOUND);

        var ex = assertThrows(RestClientException.class, () ->
                adapter.exchangeForBody(request(), new ParameterizedTypeReference<byte[]>() {
                }));

        assertTrue(ex.getMessage().contains("404"));
    }

    @TableTest("""
            Scenario                        | totalCount   | page | size | rows | expectPage | expectSize | expectTotal
            total count with pagination     | 5252         | 2    | 50   | 2    | 2          | 50         | 5252
            pagination absent falls back    | 5252         |      |      | 1    | 1          | 1          | 5252
            total absent falls back to rows |              | 3    | 10   | 3    | 3          | 10         | 3
            malformed total falls back      | not-a-number | 1    | 10   | 2    |            |            | 2
            total header is trimmed         | "  42  "     | 1    | 10   | 1    |            |            | 42
            explicit zero total wins        | 0            | 1    | 10   | 2    |            |            | 0
            """)
    void assemblesPage(String totalCount, Integer page, Integer size, int rows,
                       Integer expectPage, Integer expectSize, int expectTotal) {
        var headers = new HttpHeaders();
        if (totalCount != null) {
            headers.set("x-total-count", totalCount);
        }
        delegate.returns(rowsJson(rows), headers, HttpStatus.OK);
        var request = page != null ? requestWithPagination(page, size) : request();

        var response = adapter.exchangeForBody(request,
                new ParameterizedTypeReference<IResponse<Page<GiteaRepository>>>() {
                });

        IResponseAssert.assertThat(response).isOk()
                .dataSatisfies(p -> {
                    var context = "page=%s size=%s totalCount=%s".formatted(page, size, totalCount);
                    if (expectPage != null) {
                        assertThat(p.getMeta().getPage()).as(context).isEqualTo(expectPage);
                    }
                    if (expectSize != null) {
                        assertThat(p.getMeta().getSize()).as(context).isEqualTo(expectSize);
                    }
                    assertThat(p.getMeta().getTotal()).as(context).isEqualTo(expectTotal);
                    assertThat(p.getRows()).as(context).hasSize(rows);
                    assertThat(p.getRows().getFirst().name()).as(context).isEqualTo("a");
                });
    }

    @Test
    void successNoContentWithModelResolvesToNull() {
        delegate.returns(new byte[0], HttpStatus.NO_CONTENT);
        var response = adapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<GiteaRepository>>() {
                });

        IResponseAssert.assertThat(response).isOk()
                .hasStatus(204);
        assertNull(response.getData());
    }

    @Test
    void resetContent205SynthesizesOk() {
        delegate.returns(new byte[0], HttpStatus.RESET_CONTENT);
        var response = adapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<Void>>() {
                });

        IResponseAssert.assertThat(response).isOk()
                .hasStatus(205)
                .hasCode("RESET_CONTENT");
    }

    @Test
    void nonJsonErrorBodyFallsBackToUnknownError() {
        delegate.returns(json("<html>502 Bad Gateway</html>"), HttpStatus.INTERNAL_SERVER_ERROR);
        var response = adapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<Map<String, Object>>>() {
                });

        IResponseAssert.assertThat(response).isFailed()
                .hasStatus(500)
                .hasMessage("Failed with unknown error");
    }

    @Test
    void statusReadFailureWrapsAsConversionException() {
        var throwingAdapter = GiteaHttpExchangeAdapter.wrap(new ThrowingStatusAdapter().asRestClientAdapter());
        assertThrows(HttpMessageConversionException.class, () -> throwingAdapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<Map<String, Object>>>() {
                }));
    }

    @Test
    void nonIResponseBodyIsPassedThrough() {
        delegate.returns(json("{\"name\":\"x\"}"), HttpStatus.OK);
        Object result = adapter.exchangeForBody(request(), new ParameterizedTypeReference<Map<String, Object>>() {
        });

        assertInstanceOf(Map.class, result);
        assertEquals("x", ((Map<?, ?>) result).get("name"));
    }

    @Test
    void success200EmptyBodyWithModelResolvesToNull() {
        delegate.returns(new byte[0], HttpStatus.OK);
        var response = adapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<GiteaRepository>>() {
                });

        IResponseAssert.assertThat(response).isOk()
                .hasStatus(200);
        assertNull(response.getData());
    }

    @Test
    void malformed2xxBodyPropagatesConversionException() {
        delegate.returns(json("{not valid json"), HttpStatus.OK);
        assertThrows(RestClientException.class, () -> adapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<GiteaRepository>>() {
                }));
    }

    static final class FakeAdapter {

        private MockClientHttpResponse canned = new MockClientHttpResponse(new byte[0], HttpStatus.OK);

        private static MockClientHttpResponse jsonResponse(byte[] body, HttpStatus status) {
            MockClientHttpResponse response = new MockClientHttpResponse(body, status);
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            return response;
        }

        void returns(byte[] body, HttpStatus status) {
            this.canned = jsonResponse(body, status);
        }

        void returns(byte[] body, HttpHeaders headers, HttpStatus status) {
            this.canned = jsonResponse(body, status);
            this.canned.getHeaders().putAll(headers);
        }

        RestClientAdapter asRestClientAdapter() {
            ClientHttpRequestFactory factory = (uri, method) -> {
                MockClientHttpRequest request = new MockClientHttpRequest(method, uri);
                request.setResponse(canned);
                return request;
            };
            RestClient.Builder builder = RestClient.builder().requestFactory(factory);
            GiteaClientConfigurer.configure(builder);
            return RestClientAdapter.create(builder.build());
        }
    }

    static final class ThrowingStatusResponse implements ClientHttpResponse {

        @Override
        public HttpStatusCode getStatusCode() throws IOException {
            throw new IOException("simulated status read failure");
        }

        @Override
        public String getStatusText() throws IOException {
            throw new IOException("simulated status read failure");
        }

        @Override
        public void close() {
        }

        @Override
        public HttpHeaders getHeaders() {
            return HttpHeaders.EMPTY;
        }

        @Override
        public InputStream getBody() {
            return InputStream.nullInputStream();
        }
    }

    static final class ThrowingStatusAdapter {

        RestClientAdapter asRestClientAdapter() {
            ClientHttpRequestFactory factory = (uri, method) -> {
                MockClientHttpRequest request = new MockClientHttpRequest(method, uri);
                request.setResponse(new ThrowingStatusResponse());
                return request;
            };
            RestClient.Builder builder = RestClient.builder().requestFactory(factory);
            GiteaClientConfigurer.configure(builder);
            return RestClientAdapter.create(builder.build());
        }
    }
}
