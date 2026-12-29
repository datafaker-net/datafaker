package net.datafaker.providers.base;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toMap;

public class ObjectMethods {
    private static final Set<String> IGNORED_METHODS = Set.of("equals", "hashCode", "toString", "Builder", "stream");

    private static final ClassValue<Map<String, Method>> METHODS_BY_NAME = new ClassValue<>() {
        @Override
        protected Map<String, Method> computeValue(Class<?> type) {
            return Stream.of(type.getMethods())
                .filter(ObjectMethods::isUseful)
                .collect(toMap(Method::getName, method -> method, (m1, m2) -> m1.isBridge() ? m2 : m1));
        }
    };

    private static final ClassValue<Map<String, Method>> METHODS_BY_RETURN_TYPE = new ClassValue<>() {
        @Override
        protected Map<String, Method> computeValue(Class<?> type) {
            return Stream.of(type.getMethods())
                .filter(ObjectMethods::isUseful)
                .collect(toMap(method -> method.getReturnType().getSimpleName(), method -> method, ObjectMethods::chooseFirstByAlphabet));
        }
    };

    private static Method chooseFirstByAlphabet(Method m1, Method m2) {
        return m1.getName().compareTo(m2.getName()) < 0 ? m1 : m2;
    }

    /**
     * Later we could mark all provider methods with some annotation like "@Provider" instead of this shaky logic
     */
    private static boolean isUseful(Method method) {
        return method.getParameterCount() == 0
            && method.getDeclaringClass() != Object.class
            && method.getReturnType() != void.class
            && !IGNORED_METHODS.contains(method.getName());
    }

    public static Method getMethodByName(Object object, String methodName) {
        return METHODS_BY_NAME.get(object.getClass()).get(methodName);
    }

    @Nullable
    private static Method getMethodByReturnType(Object object, String returnTypeSimpleName) {
        return METHODS_BY_RETURN_TYPE.get(object.getClass()).get(returnTypeSimpleName);
    }

    @SuppressWarnings("unchecked")
    @Nullable
    public static <T> T executeMethodByReturnType(Object object, String returnTypeSimpleName) {
        try {
            Method method = getMethodByReturnType(object, returnTypeSimpleName);
            if (method == null) return null;
            method.setAccessible(true);
            return (T) method.invoke(object);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException("Failed to call method %s.%s()".formatted(object.getClass().getName(), returnTypeSimpleName), e);
        }
    }
}
