package com.linflame.xposedsmscode.xp.util;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Small reflection helper used by code that previously called the legacy XposedHelpers.
 * It only performs ordinary Java reflection; hook registration stays on LibXposed API 102.
 */
public final class XpReflection {
    private XpReflection() {
    }

    public static Object callStaticMethod(Class<?> type, String name, Object... args) throws Throwable {
        return invoke(findMethod(type, name, args), null, args);
    }

    public static Object callMethod(Object target, String name, Object... args) throws Throwable {
        if (target == null) throw new NullPointerException("target");
        return invoke(findMethod(target.getClass(), name, args), target, args);
    }

    public static Object getObjectField(Object target, String name) throws Throwable {
        return field(target.getClass(), name).get(target);
    }

    public static int getStaticIntField(Class<?> type, String name) throws Throwable {
        return field(type, name).getInt(null);
    }

    public static void setIntField(Object target, String name, int value) throws Throwable {
        field(target.getClass(), name).setInt(target, value);
    }

    public static void setLongField(Object target, String name, long value) throws Throwable {
        field(target.getClass(), name).setLong(target, value);
    }

    public static Method findMethodExactIfExists(Class<?> type, String name, Class<?>... params) {
        try {
            return accessible(type.getDeclaredMethod(name, params));
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static Method accessible(Method method) {
        method.setAccessible(true);
        return method;
    }

    private static Method findMethod(Class<?> type, String name, Object[] args) throws NoSuchMethodException {
        Class<?> current = type;
        while (current != null) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(name) && matches(method.getParameterTypes(), args)) {
                    return accessible(method);
                }
            }
            current = current.getSuperclass();
        }
        for (Method method : type.getMethods()) {
            if (method.getName().equals(name) && matches(method.getParameterTypes(), args)) {
                return accessible(method);
            }
        }
        throw new NoSuchMethodException(type.getName() + "#" + name);
    }

    private static boolean matches(Class<?>[] parameterTypes, Object[] args) {
        if (args == null) args = new Object[0];
        if (parameterTypes.length != args.length) return false;
        for (int i = 0; i < parameterTypes.length; i++) {
            Class<?> parameterType = parameterTypes[i];
            Object arg = args[i];
            if (arg == null) {
                if (parameterType.isPrimitive()) return false;
            } else if (!wrap(parameterType).isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> wrap(Class<?> type) {
        if (!type.isPrimitive()) return type;
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == boolean.class) return Boolean.class;
        if (type == byte.class) return Byte.class;
        if (type == short.class) return Short.class;
        if (type == char.class) return Character.class;
        if (type == float.class) return Float.class;
        if (type == double.class) return Double.class;
        return Void.class;
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(type.getName() + "#" + name);
    }

    private static Object invoke(Method method, Object target, Object[] args) throws Throwable {
        try {
            return method.invoke(Modifier.isStatic(method.getModifiers()) ? null : target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        }
    }
}
