/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.support;

import org.assertj.core.api.AbstractAssert;
import org.assertj.core.api.AbstractObjectAssert;
import org.assertj.core.api.Assertions;
import org.febit.common.test.jsonpath.JsonPathAssert;
import org.febit.lang.jackson.JacksonStandard;
import org.febit.lang.protocol.IResponse;
import tools.jackson.databind.json.JsonMapper;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * AssertJ assertions for {@link IResponse}.
 *
 * <p>Prefer {@link #extractingData()} / {@link #extracting(Function)} to keep the type inferred.
 */
public class IResponseAssert<T> extends AbstractAssert<IResponseAssert<T>, IResponse<T>> {

    private static final JsonMapper MAPPER = JacksonStandard.standard(JsonMapper.builder()).build();

    public IResponseAssert(IResponse<T> actual) {
        super(actual, IResponseAssert.class);
    }

    public static <T> IResponseAssert<T> assertThat(IResponse<T> actual) {
        return new IResponseAssert<>(actual);
    }

    public IResponseAssert<T> isOk() {
        isNotNull();
        if (!actual.isSuccess()) {
            failWithMessage(
                    "Expected a successful response (isSuccess()==true) but got a failure: status=%s, code=%s, message=%s",
                    actual.getStatus(), actual.getCode(), actual.getMessage());
        }
        return this;
    }

    public IResponseAssert<T> isOkWithStatus(int expectedStatus) {
        isOk();
        return hasStatus(expectedStatus);
    }

    public IResponseAssert<T> isFailed() {
        isNotNull();
        if (actual.isSuccess()) {
            failWithMessage("Expected a failed response (isSuccess()==false) but got success: status=%s", actual.getStatus());
        }
        return this;
    }

    public IResponseAssert<T> isFailedWithStatus(int expectedStatus) {
        isFailed();
        return hasStatus(expectedStatus);
    }

    public IResponseAssert<T> hasStatus(int expectedStatus) {
        isNotNull();
        if (actual.getStatus() != expectedStatus) {
            failWithMessage(
                    "Expected response status <%s> but got <%s> (code=%s, message=%s)",
                    expectedStatus, actual.getStatus(), actual.getCode(), actual.getMessage());
        }
        return this;
    }

    public IResponseAssert<T> hasCode(String expectedCode) {
        isNotNull();
        Assertions.assertThat(actual.getCode()).isEqualTo(expectedCode);
        return this;
    }

    public IResponseAssert<T> hasMessage(String expectedMessage) {
        isNotNull();
        Assertions.assertThat(actual.getMessage()).isEqualTo(expectedMessage);
        return this;
    }

    public IResponseAssert<T> hasData() {
        isNotNull();
        if (actual.getData() == null) {
            failWithMessage("Expected response data (getData()!=null) but got null: status=%s, message=%s",
                    actual.getStatus(), actual.getMessage());
        }
        return this;
    }

    public IResponseAssert<T> hasNoData() {
        isNotNull();
        if (actual.getData() != null) {
            failWithMessage("Expected no response data (getData()==null) but got: %s", actual.getData());
        }
        return this;
    }

    public IResponseAssert<T> dataSatisfies(Consumer<? super T> requirements) {
        hasData();
        requirements.accept(actual.getData());
        return this;
    }

    public AbstractObjectAssert<?, T> extractingData() {
        hasData();
        return Assertions.assertThat(actual.getData());
    }

    public <V> AbstractObjectAssert<?, V> extracting(Function<? super T, ? extends V> extractor) {
        hasData();
        return Assertions.assertThat(extractor.apply(actual.getData()));
    }

    public JsonPathAssert<T> jsonPath() {
        hasData();
        String json;
        try {
            json = MAPPER.writeValueAsString(actual.getData());
        } catch (RuntimeException e) {
            throw new IllegalStateException("Cannot serialize IResponse.data to JSON for a JsonPath assertion", e);
        }
        return JsonPathAssert.assertJsonPath(json);
    }
}
