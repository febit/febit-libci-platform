/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.config;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpRequestValues;

import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.test.support.IResponseAssert;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GitLabHttpExchangeAdapterTest {

    private final FakeAdapter delegate = new FakeAdapter();
    private final GitLabHttpExchangeAdapter adapter = GitLabHttpExchangeAdapter.wrap(delegate.asRestClientAdapter());

    private static HttpRequestValues request() {
        return HttpRequestValues.builder().setHttpMethod(HttpMethod.GET).build();
    }

    private static HttpRequestValues requestWithPagination(int page, int size) {
        return HttpRequestValues.builder()
                .setHttpMethod(HttpMethod.GET)
                .addAttribute(GitLabPaginationArgumentResolver.ATTR_PAGINATION, Pagination.of(page, size))
                .build();
    }

    private static byte[] json(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void okObject() {
        delegate.returns(json("{\"name\":\"x\"}"), HttpStatus.OK);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<GitLabProject>>() {
        });

        IResponseAssert.assertThat(response).isOk().hasStatus(200).hasCode("OK");
        assertEquals("x", response.getData().name());
    }

    @Test
    void decodesStringErrorMessage() {
        delegate.returns(json("{\"message\":\"branch not found\"}"), HttpStatus.NOT_FOUND);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<GitLabProject>>() {
        });

        IResponseAssert.assertThat(response).isFailed().hasStatus(404).hasMessage("branch not found");
    }

    @Test
    void decodesErrorFieldWhenMessageIsAbsent() {
        delegate.returns(json("{\"error\":\"401 Unauthorized\"}"), HttpStatus.UNAUTHORIZED);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<GitLabProject>>() {
        });

        IResponseAssert.assertThat(response).isFailed().hasStatus(401).hasMessage("401 Unauthorized");
    }

    @Test
    void unknownErrorMessage() {
        delegate.returns(json("{}"), HttpStatus.INTERNAL_SERVER_ERROR);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<GitLabProject>>() {
        });

        IResponseAssert.assertThat(response).isFailed().hasMessage("Failed with unknown error");
    }

    @Test
    void assemblesPageFromXTotal() {
        var headers = new HttpHeaders();
        headers.set("X-Total", "42");
        delegate.returns(json("[{\"name\":\"a\"}]"), headers, HttpStatus.OK);

        var response = adapter.exchangeForBody(requestWithPagination(2, 10),
                new ParameterizedTypeReference<IResponse<Page<GitLabProject>>>() {
                });

        IResponseAssert.assertThat(response).isOk().dataSatisfies(page -> {
            assertEquals(2, page.getMeta().getPage());
            assertEquals(10, page.getMeta().getSize());
            assertEquals(42, page.getMeta().getTotal());
            assertThat(page.getRows()).hasSize(1).first().extracting(GitLabProject::name).isEqualTo("a");
        });
    }

    @Test
    void fallsBackToRowCountWhenTotalIsMissing() {
        delegate.returns(json("[{\"name\":\"a\"},{\"name\":\"b\"}]"), HttpStatus.OK);

        var response = adapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<Page<GitLabProject>>>() {
                });

        IResponseAssert.assertThat(response).isOk().dataSatisfies(page -> {
            assertEquals(2, page.getMeta().getTotal());
            assertThat(page.getRows()).hasSize(2);
        });
    }

    @Test
    void fallsBackToRowCountWhenTotalIsMalformed() {
        var headers = new HttpHeaders();
        headers.set("X-Total", "not-a-number");
        delegate.returns(json("[{\"name\":\"a\"}]"), headers, HttpStatus.OK);

        var response = adapter.exchangeForBody(request(),
                new ParameterizedTypeReference<IResponse<Page<GitLabProject>>>() {
                });

        IResponseAssert.assertThat(response).isOk().dataSatisfies(page -> assertEquals(1, page.getMeta().getTotal()));
    }

    @Test
    void noContentSynthesizesOk() {
        delegate.returns(new byte[0], HttpStatus.NO_CONTENT);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<Void>>() {
        });

        IResponseAssert.assertThat(response).isOk().hasCode("NO_CONTENT");
        assertNull(response.getData());
    }

    @Test
    void blankMessageFallsBackToErrorField() {
        delegate.returns(json("{\"message\":\"   \",\"error\":\"401 Unauthorized\"}"), HttpStatus.UNAUTHORIZED);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<GitLabProject>>() {
        });

        IResponseAssert.assertThat(response).isFailed().hasStatus(401).hasMessage("401 Unauthorized");
    }

    @Test
    void resetContentSynthesizesOk() {
        delegate.returns(new byte[0], HttpStatus.RESET_CONTENT);
        var response = adapter.exchangeForBody(request(), new ParameterizedTypeReference<IResponse<Void>>() {
        });

        IResponseAssert.assertThat(response).isOk().hasCode("RESET_CONTENT");
        assertNull(response.getData());
    }

    @Test
    void rawBodySucceedsOn2xx() {
        delegate.returns(json("file"), HttpStatus.OK);
        var body = adapter.exchangeForBody(request(), new ParameterizedTypeReference<byte[]>() {
        });

        assertArrayEquals(json("file"), body);
    }

    @Test
    void xTotalHeaderIsTrimmed() {
        var headers = new HttpHeaders();
        headers.set("X-Total", "  42  ");
        delegate.returns(json("[{\"name\":\"a\"}]"), headers, HttpStatus.OK);

        var response = adapter.exchangeForBody(requestWithPagination(1, 10),
                new ParameterizedTypeReference<IResponse<Page<GitLabProject>>>() {
                });

        IResponseAssert.assertThat(response).isOk().dataSatisfies(page -> assertEquals(42, page.getMeta().getTotal()));
    }

    @Test
    void rawBodyFailureThrows() {
        delegate.returns(json("<html>not found</html>"), HttpStatus.NOT_FOUND);

        var ex = assertThrows(RestClientException.class,
                () -> adapter.exchangeForBody(request(), new ParameterizedTypeReference<byte[]>() {
                }));

        assertTrue(ex.getMessage().contains("404"));
    }

    static final class FakeAdapter {

        private MockClientHttpResponse canned = new MockClientHttpResponse(new byte[0], HttpStatus.OK);

        void returns(byte[] body, HttpStatus status) {
            var response = new MockClientHttpResponse(body, status);
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            canned = response;
        }

        void returns(byte[] body, HttpHeaders headers, HttpStatus status) {
            returns(body, status);
            canned.getHeaders().putAll(headers);
        }

        RestClientAdapter asRestClientAdapter() {
            ClientHttpRequestFactory factory = (uri, method) -> {
                MockClientHttpRequest request = new MockClientHttpRequest(method, uri);
                request.setResponse(canned);
                return request;
            };
            RestClient.Builder builder = RestClient.builder().requestFactory(factory);
            GitLabClientConfigurer.configure(builder);
            return RestClientAdapter.create(builder.build());
        }
    }
}
