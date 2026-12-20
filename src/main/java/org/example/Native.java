package org.example;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class Native {
    public static <T> T load(Path path, Class<T> interfaceClass) {
        checkInterface(interfaceClass);
        var symbolLookup = SymbolLookup.libraryLookup(path, Arena.global());
        return createProxy(symbolLookup, interfaceClass);
    }

    public static <T> T load(String name, Class<T> interfaceClass) {
        checkInterface(interfaceClass);
        var symbolLookup = SymbolLookup.libraryLookup(name, Arena.global());
        return createProxy(symbolLookup, interfaceClass);
    }

    private static void checkInterface(Class<?> interfaceClass) {
        if (!interfaceClass.isInterface()) {
            throw new IllegalArgumentException("Поддерживается только интерфейс");
        }
    }

    private static <T> T createProxy(SymbolLookup symbolLookup, Class<T> interfaceClass) {
        Map<Method, MethodHandle> handles = new HashMap<>();
        for (Method method : interfaceClass.getMethods()) {
            handles.put(method, findMethod(symbolLookup, method));
        }
        Object interfaceClassImpl = Proxy.newProxyInstance(
                interfaceClass.getClassLoader(),
                new Class[]{interfaceClass},
                (proxy, method, args) -> {
                    var handle = handles.get(method);
                    return handle.invokeWithArguments(args);
                }
        );
        return interfaceClass.cast(interfaceClassImpl);
    }

    private static MethodHandle findMethod(SymbolLookup symbolLookup, Method method) {
        NativeName annotation = method.getAnnotation(NativeName.class);
        String name;
        if (annotation != null) {
            name = annotation.value();
        } else {
            name = method.getName();
        }

        var address = symbolLookup.find(name).orElseThrow(() -> new RuntimeException("Не найдена функция " + name));
        var signature = toDescriptor(method);
        return Linker.nativeLinker().downcallHandle(address, signature);
    }
    private static FunctionDescriptor toDescriptor(Method method) {
        Class<?>[] parameterTypes = method.getParameterTypes();
        MemoryLayout[] argumentLayouts = new MemoryLayout[parameterTypes.length];
        for (int i = 0; i < parameterTypes.length; i++) {
            argumentLayouts[i] = toLayout(parameterTypes[i]);
        }

        if (method.getReturnType() == void.class) {
            return FunctionDescriptor.ofVoid(argumentLayouts);
        }
        return FunctionDescriptor.of(toLayout(method.getReturnType()), argumentLayouts);
    }

    private static ValueLayout toLayout(Class<?> type) {
        return switch (type.getName()) {
            case "int" -> ValueLayout.JAVA_INT;
            case "long" -> ValueLayout.JAVA_LONG;
            case "float" -> ValueLayout.JAVA_FLOAT;
            case "double" -> ValueLayout.JAVA_DOUBLE;
            default -> throw new IllegalArgumentException(
                    "Неподдерживаемый тип: " + type.getTypeName());
        };
    }
}
