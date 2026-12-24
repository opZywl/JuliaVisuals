/*
 * Julia
 * A visual customization mod for Minecraft using Minecraft Forge.
 * https://github.com/opZywl/juliavisuals
 * Reference: https://lucas-lima.xyz
 */

package xyz.zywl.visuals.injection;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class LunarRuntime {
    private static final String NAME_MAP = "lunar/searge2lunar_1.8.9.kin";
    private static final String NAME_MAP_JAR = "lunar-platform-mappings-v1_8.jar";
    private static final int NAME_MAP_MAGIC = 0x05E8F046;
    private static final Pattern SEARGE = Pattern.compile("(?:func|field)_[0-9]+_[A-Za-z_]+");
    private static final String CONTROLLER_HOOK = "xyz.zywl.visuals.hook.HostHooks$FvPlayerController";
    private static final String VANILLA_CONTROLLER = "net/minecraft/client/multiplayer/PlayerControllerMP";
    private static final String OPTIFINE_CONTROLLER = "net.optifine.override.PlayerControllerOF";

    private LunarRuntime() {
    }

    static ClassLoader loader(ClassLoader game, File jar) throws IOException {
        return new RenamingLoader(game, new JarFile(jar), jar, readNames(game));
    }

    private static Map<String, String> readNames(ClassLoader game) throws IOException {
        try (InputStream raw = openNameMap(game)) {
            if (raw == null) {
                throw new IllegalStateException("This client is not supported. Julia runs on Lunar Client 1.8.9 and on Minecraft 1.8.9 with Forge.");
            }
            DataInputStream in = new DataInputStream(new BufferedInputStream(raw, 1 << 16));
            if (in.readInt() != NAME_MAP_MAGIC) {
                throw new IllegalStateException("This Lunar Client version uses a name map Julia cannot read. Update Julia.");
            }
            in.readByte();
            long classes = in.readLong();
            Map<String, String> names = new HashMap<String, String>(32768);
            for (long i = 0; i < classes; i++) {
                readClass(in, names);
            }
            return names;
        }
    }

    private static InputStream openNameMap(ClassLoader game) throws IOException {
        InputStream in = game.getResourceAsStream(NAME_MAP);
        if (in == null) {
            in = ClassLoader.getSystemResourceAsStream(NAME_MAP);
        }
        if (in != null) {
            return in;
        }
        for (String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
            if (!entry.endsWith(NAME_MAP_JAR)) {
                continue;
            }
            final ZipFile archive = new ZipFile(entry);
            ZipEntry map = archive.getEntry(NAME_MAP);
            if (map != null) {
                return new java.io.FilterInputStream(archive.getInputStream(map)) {
                    @Override
                    public void close() throws IOException {
                        super.close();
                        archive.close();
                    }
                };
            }
            archive.close();
        }
        return null;
    }

    private static void readClass(DataInputStream in, Map<String, String> names) throws IOException {
        in.readUTF();
        in.readUTF();
        int inner = in.readInt();
        for (int i = 0; i < inner; i++) {
            readClass(in, names);
        }
        readMembers(in, names);
        readMembers(in, names);
    }

    private static void readMembers(DataInputStream in, Map<String, String> names) throws IOException {
        int count = in.readInt();
        for (int i = 0; i < count; i++) {
            String searge = in.readUTF();
            in.readUTF();
            names.put(searge, in.readUTF());
        }
    }

    private static boolean hasOptifineController(ClassLoader parent) {
        try {
            Class.forName(OPTIFINE_CONTROLLER, false, parent);
            return true;
        } catch (ClassNotFoundException | LinkageError absent) {
            return false;
        }
    }

    static byte[] rename(byte[] original, Map<String, String> names, String oldClass, String newClass) throws IOException {
        DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(original));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(original.length + 256);
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(in.readInt());
        out.writeInt(in.readInt());
        int count = in.readUnsignedShort();
        out.writeShort(count);
        for (int i = 1; i < count; i++) {
            int tag = in.readUnsignedByte();
            out.writeByte(tag);
            int size;
            switch (tag) {
                case 1:
                    byte[] text = new byte[in.readUnsignedShort()];
                    in.readFully(text);
                    byte[] renamed = renameText(text, names);
                    if (oldClass != null && oldClass.equals(new String(renamed, StandardCharsets.ISO_8859_1))) {
                        renamed = newClass.getBytes(StandardCharsets.ISO_8859_1);
                    }
                    out.writeShort(renamed.length);
                    out.write(renamed);
                    continue;
                case 3:
                case 4:
                case 9:
                case 10:
                case 11:
                case 12:
                case 17:
                case 18:
                    size = 4;
                    break;
                case 5:
                case 6:
                    size = 8;
                    i++;
                    break;
                case 7:
                case 8:
                case 16:
                case 19:
                case 20:
                    size = 2;
                    break;
                case 15:
                    size = 3;
                    break;
                default:
                    throw new IOException("Unknown constant pool tag " + tag);
            }
            byte[] value = new byte[size];
            in.readFully(value);
            out.write(value);
        }
        int position = original.length - in.available();
        out.write(original, position, original.length - position);
        return bytes.toByteArray();
    }

    private static byte[] renameText(byte[] text, Map<String, String> names) {
        String value = new String(text, StandardCharsets.ISO_8859_1);
        if (!value.contains("func_") && !value.contains("field_")) {
            return text;
        }
        Matcher matcher = SEARGE.matcher(value);
        StringBuffer result = new StringBuffer(value.length());
        boolean changed = false;
        while (matcher.find()) {
            String target = names.get(matcher.group());
            if (target != null) {
                changed = true;
                matcher.appendReplacement(result, Matcher.quoteReplacement(target));
            }
        }
        if (!changed) {
            return text;
        }
        matcher.appendTail(result);
        return result.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private static final class RenamingLoader extends ClassLoader {
        private static final String ENTRY = LunarRuntime.class.getName().substring(0, LunarRuntime.class.getName().lastIndexOf('.') + 1);
        private static final String OWN = ENTRY.substring(0, ENTRY.lastIndexOf('.', ENTRY.length() - 2) + 1);
        private final JarFile archive;
        private final File file;
        private final Map<String, String> names;

        RenamingLoader(ClassLoader parent, JarFile archive, File file, Map<String, String> names) {
            super(parent);
            this.archive = archive;
            this.file = file;
            this.names = names;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!name.startsWith(OWN) || name.startsWith(ENTRY)) {
                return super.loadClass(name, resolve);
            }
            synchronized (this.getClassLoadingLock(name)) {
                Class<?> loaded = this.findLoadedClass(name);
                if (loaded == null) {
                    loaded = this.findClass(name);
                }
                if (resolve) {
                    this.resolveClass(loaded);
                }
                return loaded;
            }
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            JarEntry entry = this.archive.getJarEntry(name.replace('.', '/') + ".class");
            if (entry == null) {
                throw new ClassNotFoundException(name);
            }
            try (InputStream in = this.archive.getInputStream(entry)) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream(Math.max(1024, (int) entry.getSize()));
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    bytes.write(buffer, 0, read);
                }
                boolean optifineController = CONTROLLER_HOOK.equals(name) && hasOptifineController(this.getParent());
                byte[] renamed = rename(bytes.toByteArray(), this.names,
                    optifineController ? VANILLA_CONTROLLER : null,
                    optifineController ? OPTIFINE_CONTROLLER.replace('.', '/') : null);
                return this.defineClass(name, renamed, 0, renamed.length);
            } catch (IOException failure) {
                throw new ClassNotFoundException(name, failure);
            }
        }

        @Override
        protected URL findResource(String name) {
            if (this.archive.getJarEntry(name) == null) {
                return null;
            }
            try {
                return new URL("jar:" + this.file.toURI() + "!/" + name);
            } catch (MalformedURLException invalid) {
                return null;
            }
        }
    }
}
