package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.util.ClassUtils;

class DtoSecretsTest {

    private static final String RESPONSE_PACKAGE = "com.sentry.backend.dto.response";

    private static final List<String> FORBIDDEN_WORDS = List.of("password", "token", "hash", "secret");

    private static final Set<String> ALLOWED_FIELDS = Set.of(
        "CreatedProjectResponse.uploadToken"
    );

    static Stream<Class<?>> responseRecords() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(Record.class));

        return scanner.findCandidateComponents(RESPONSE_PACKAGE).stream()
            .map(BeanDefinition::getBeanClassName)
            .map(DtoSecretsTest::loadClass);
    }

    private static Class<?> loadClass(String className) {
        try {
            return ClassUtils.forName(className, DtoSecretsTest.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Classe introuvable : " + className, e);
        }
    }

    @Test
    void scanner_findsResponseRecords() {
        assertThat(responseRecords()).isNotEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("responseRecords")
    void response_exposesNoSecret(Class<?> type) {
        List<String> leaks = new ArrayList<>();
        collectLeaks(type, new HashSet<>(), leaks);

        assertThat(leaks)
            .as("Champs sensibles exposés par %s", type.getSimpleName())
            .isEmpty();
    }

    private static void collectLeaks(Class<?> type, Set<Class<?>> visited, List<String> leaks) {
        if (!type.isRecord() || !visited.add(type)) {
            return;
        }

        for (RecordComponent component : type.getRecordComponents()) {
            String fieldName = type.getSimpleName() + "." + component.getName();
            String lowerName = component.getName().toLowerCase(Locale.ROOT);

            if (!ALLOWED_FIELDS.contains(fieldName) && FORBIDDEN_WORDS.stream().anyMatch(lowerName::contains)) {
                leaks.add(fieldName);
            }

            collectLeaks(component.getType(), visited, leaks);

            if (component.getGenericType() instanceof ParameterizedType parameterized) {
                for (Type argument : parameterized.getActualTypeArguments()) {
                    if (argument instanceof Class<?> argumentClass) {
                        collectLeaks(argumentClass, visited, leaks);
                    }
                }
            }
        }
    }
}
