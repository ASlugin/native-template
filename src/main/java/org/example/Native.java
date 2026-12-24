package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class Native {

    private static final Map<Class<?>, ValueLayout> TYPES = Map.of(
            int.class, ValueLayout.JAVA_INT,
            long.class, ValueLayout.JAVA_LONG,
            float.class, ValueLayout.JAVA_FLOAT,
            double.class, ValueLayout.JAVA_DOUBLE
    );

    private Native() {}

    public static <T> T load(String library, Class<T> api) {
        if (!api.isInterface()) {
            throw new IllegalArgumentException("Expected an interface: " + api.getName());
        }

        SymbolLookup lookup;
        try {
            lookup = SymbolLookup.libraryLookup(library, Arena.ofAuto());
        } catch (IllegalArgumentException | UnsatisfiedLinkError e) {
            throw new IllegalArgumentException("Failed to load library " + library, e);
        }

        var linker = Linker.nativeLinker();
        var functions = new HashMap<Method, MethodHandle>();
        for (Method method : api.getMethods()) {
            if (!Modifier.isAbstract(method.getModifiers())) {
                continue;
            }
            var signature = descriptor(method);
            var annotation = method.getAnnotation(NativeName.class);
            String name = annotation == null ? method.getName() : annotation.value();
            var address = lookup.find(name).orElseThrow(() -> new IllegalArgumentException(
                    "Function " + name + " not found in library " + library + " for method " + method));
            functions.put(method, linker.downcallHandle(address, signature));
        }

        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> api.getName() + "[" + library + "]";
                    default -> throw new AssertionError(method);
                };
            }
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            return functions.get(method).invokeWithArguments(args);
        };
        return api.cast(Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api}, handler));
    }

    private static FunctionDescriptor descriptor(Method method) {
        var types = method.getParameterTypes();
        var arguments = new ValueLayout[types.length];
        for (int i = 0; i < types.length; i++) {
            arguments[i] = layout(types[i], method);
        }
        return method.getReturnType() == void.class
                ? FunctionDescriptor.ofVoid(arguments)
                : FunctionDescriptor.of(layout(method.getReturnType(), method), arguments);
    }

    private static ValueLayout layout(Class<?> type, Method method) {
        var layout = TYPES.get(type);
        if (layout == null) {
            throw new IllegalArgumentException("Unsupported type " + type.getTypeName() + " in " + method);
        }
        return layout;
    }
}
