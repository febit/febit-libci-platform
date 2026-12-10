/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model;

import org.febit.common.jooq.SearchForm;
import org.febit.common.jooq.SortUtils;
import org.febit.common.jooq.annotation.CriterionMapping;
import org.febit.common.jooq.annotation.OrderMappingBy;
import org.febit.lang.protocol.Sort;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.OrderField;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;

import lombok.experimental.UtilityClass;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@UtilityClass
public class SearchFormFilterFixture {

    private static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);
    private static final String GENERATED_TABLE_PACKAGE = "org.febit.libci.platform.jmodel.table.T";

    public static final String NOT_DELETED = "\"deleted_at\" is null";
    public static final String NOT_DEREGISTERED = "runner.deregistered_at is null";
    public static final String NOT_REVOKED = "\"revoked_at\" is null";

    public static void assertOnlyDefaultConditions(Class<? extends SearchForm> filterType, String... expected) {
        var rendered = renderConditions(emptyConditionsOf(filterType));
        assertThat(rendered).containsExactlyInAnyOrder(normalizeExpectedSql(expected));
    }

    public static void assertNotDeletedByDefault(Class<? extends SearchForm> filterType) {
        assertOnlyDefaultConditions(filterType, NOT_DELETED);
    }

    public static void assertNotDeregisteredByDefault(Class<? extends SearchForm> filterType) {
        assertOnlyDefaultConditions(filterType, NOT_DEREGISTERED);
    }

    public static void assertNotRevokedByDefault(Class<? extends SearchForm> filterType) {
        assertOnlyDefaultConditions(filterType, NOT_REVOKED);
    }

    public static void assertConditionsForFields(
            Class<? extends SearchForm> filterType,
            List<String> fieldNames,
            String... expected
    ) {
        try {
            var form = newFilter(filterType);
            for (var name : fieldNames) {
                var field = findField(filterType, name);
                field.setAccessible(true);
                if (field.get(form) != null) {
                    continue;
                }
                var value = sampleValue(field.getType(), field.getGenericType());
                if (value != null) {
                    field.set(form, value);
                }
            }
            var rendered = renderConditions(form.toConditions(DSL_CONTEXT));
            assertThat(rendered).containsExactlyInAnyOrder(normalizeExpectedSql(expected));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void assertSortWhitelist(Class<? extends SearchForm> filterType) {
        var form = newFilter(filterType);
        var orderBy = filterType.getAnnotation(OrderMappingBy.class);
        if (orderBy == null) {
            assertSortRejected(form, "notSortable");
            return;
        }
        for (var field : orderBy.value().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            var mapping = field.getAnnotation(CriterionMapping.class);
            assertNotNull(mapping, filterType.getSimpleName() + "." + field.getName());
            var column = mapping.value().isEmpty() ? toSqlColumnName(field.getName()) : mapping.value();
            var expected = DSL.field(DSL.name(column), field.getType());
            assertSortResolvesTo(form, Sort.asc(field.getName()), expected.asc());
            assertSortResolvesTo(form, Sort.desc(field.getName()), expected.desc());
            assertSortResolvesTo(form, Sort.of(field.getName(), null), expected.asc());
        }
        assertSortRejected(form, "notSortable");
    }

    private static List<Condition> emptyConditionsOf(Class<? extends SearchForm> filterType) {
        try {
            var form = newFilter(filterType);
            for (var field : filterType.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                if (field.get(form) != null) {
                    continue;
                }
                if (field.getType() == String.class) {
                    field.set(form, "");
                } else if (Collection.class.isAssignableFrom(field.getType())) {
                    field.set(form, Set.class.isAssignableFrom(field.getType()) ? Set.of() : List.of());
                }
            }
            return form.toConditions(DSL_CONTEXT);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static SearchForm newFilter(Class<? extends SearchForm> filterType) {
        ensureEnumTypesRegistered(filterType);
        try {
            return filterType.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // CriterionBindings uses static DSL.field(name, enumType); an enum converter enters jOOQ's
    // static type registry only while its generated table class initialises.
    private static void ensureEnumTypesRegistered(Class<? extends SearchForm> filterType) {
        var name = filterType.getSimpleName();
        if (!name.endsWith("Filter")) {
            return;
        }
        var entityName = name.substring(0, name.length() - "Filter".length());
        if (entityName.endsWith("Admin")) {
            entityName = entityName.substring(0, entityName.length() - "Admin".length());
        }
        var tableClass = GENERATED_TABLE_PACKAGE + entityName;
        try {
            Class.forName(tableClass);
        } catch (ClassNotFoundException _) {
            // Filter without a generated table needs no enum converter registration.
        }
    }

    private static Field findField(Class<?> filterType, String name) {
        for (var field : filterType.getDeclaredFields()) {
            if (field.getName().equals(name)) {
                return field;
            }
        }
        throw new IllegalArgumentException("No field " + name + " on " + filterType.getSimpleName());
    }

    private static Object sampleValue(Class<?> type, Type genericType) {
        if (type == String.class) {
            return "probe";
        }
        if (type == Boolean.class || type == boolean.class) {
            return Boolean.TRUE;
        }
        if (type == Long.class || type == long.class) {
            return 7L;
        }
        if (type == Integer.class || type == int.class) {
            return 7;
        }
        if (type == UUID.class) {
            return UUID.fromString("11111111-2222-7333-8444-555555555555");
        }
        if (type == Instant.class) {
            return Instant.parse("2026-02-01T00:00:00Z");
        }
        if (type.isEnum()) {
            return type.getEnumConstants()[0];
        }
        if (Collection.class.isAssignableFrom(type)) {
            Type component = Object.class;
            if (genericType instanceof ParameterizedType pt) {
                component = pt.getActualTypeArguments()[0];
            }
            var value = component instanceof Class<?> componentClass
                    ? sampleValue(componentClass, component)
                    : null;
            if (value == null) {
                return null;
            }
            return Set.class.isAssignableFrom(type) ? Set.of(value) : List.of(value);
        }
        return null;
    }

    private static void assertSortResolvesTo(SearchForm form, Sort sort, OrderField<?> expected) {
        var actual = SortUtils.resolve(List.of(sort), form).getFirst();
        assertEquals(normalizeSql(DSL_CONTEXT.render(expected)), normalizeSql(DSL_CONTEXT.render(actual)));
    }

    private static List<String> renderConditions(List<Condition> conditions) {
        return conditions.stream().map(DSL_CONTEXT::render).map(SearchFormFilterFixture::normalizeSql).toList();
    }

    private static String[] normalizeExpectedSql(String... sqls) {
        return Arrays.stream(sqls).map(SearchFormFilterFixture::normalizeSql).toArray(String[]::new);
    }

    // Quoting, schema qualification and whitespace are jOOQ render details, not filter semantics.
    private static String normalizeSql(String sql) {
        return sql.replace("\"", "")
                .replaceAll("\\b[a-z_][a-z0-9_]*\\.(?=[a-z_][a-z0-9_]*\\.)", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static void assertSortRejected(SearchForm form, String property) {
        var sorts = List.of(Sort.asc(property));
        var error = assertThrows(IllegalArgumentException.class,
                () -> SortUtils.resolve(sorts, form));
        assertEquals("Not support sort by property: " + property, error.getMessage());
    }

    private static String toSqlColumnName(String name) {
        var out = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            var c = name.charAt(i);
            if (Character.isUpperCase(c)) {
                out.append('_').append(Character.toLowerCase(c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
