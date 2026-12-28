package toni.missingmodschecker;

import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;

/** Reaches {@link JnaCalls}, through the JNA that Minecraft ships. Every call can fail, so the caller needs a plan without it. */
public final class Jna {
    private static Class<?> calls;

    private Jna() {}

    public static synchronized Object call(String method, Object... args) throws Throwable {
        if (calls == null) calls = load();
        try {
            for (var m : calls.getMethods()) if (m.getName().equals(method)) return m.invoke(null, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
        throw new NoSuchMethodException(method);
    }

    /** Fabric hides the game's libraries from mods until later in the start, but Java's own class loader has them. */
    private static Class<?> load() throws Exception {
        String name = JnaCalls.class.getName();
        try {
            Class.forName("com.sun.jna.NativeLibrary");
            return JnaCalls.class;
        } catch (ClassNotFoundException | LinkageError hidden) {
            return new ClassLoader(ClassLoader.getSystemClassLoader()) {
                @Override
                protected Class<?> findClass(String wanted) throws ClassNotFoundException {
                    if (!wanted.equals(name)) throw new ClassNotFoundException(wanted);
                    try (InputStream in = Jna.class.getResourceAsStream("JnaCalls.class")) {
                        byte[] bytes = in.readAllBytes();
                        return defineClass(wanted, bytes, 0, bytes.length);
                    } catch (Exception e) {
                        throw new ClassNotFoundException(wanted, e);
                    }
                }
            }.loadClass(name);
        }
    }
}
