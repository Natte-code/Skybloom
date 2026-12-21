import java.io.*;
import java.util.*;
import java.util.jar.*;

// Fails the build if a class that a dedicated server may load refers to client-only code.
// Classes under dev/skybloom/<loader>/client/ are client-only and may use anything; every
// other class in the jar is checked. The check reads each class's constant pool, so it also
// sees types that only appear in field, method and lambda signatures. On Fabric the jar is
// remapped to intermediary names, so vanilla client classes (net/minecraft/class_NNN) cannot
// be recognised there; Fabric API's client package and our own client package still are.
class SideCheck {
    static List<String> forbidden(String loader) {
        return List.of("dev/skybloom/" + loader + "/client/", "net/minecraft/client/",
            "com/mojang/blaze3d/", "net/fabricmc/fabric/api/client/", "net/neoforged/neoforge/client/");
    }

    static List<String> violations(File file, String loader) throws IOException {
        String client = "dev/skybloom/" + loader + "/client/";
        var found = new ArrayList<String>();
        try (var jar = new JarFile(file)) {
            for (var entry : Collections.list(jar.entries())) {
                String name = entry.getName();
                if (!name.endsWith(".class") || name.startsWith(client) || name.startsWith("META-INF/")) continue;
                try (var in = new DataInputStream(new BufferedInputStream(jar.getInputStream(entry)))) {
                    for (String text : utf8Constants(in))
                        for (String prefix : forbidden(loader))
                            if (text.startsWith(prefix) || text.contains("L" + prefix))
                                found.add(name + " -> " + text);
                }
            }
        }
        return found;
    }

    static List<String> utf8Constants(DataInputStream in) throws IOException {
        if (in.readInt() != 0xCAFEBABE) throw new IOException("not a class file");
        in.readUnsignedShort();
        in.readUnsignedShort();
        int count = in.readUnsignedShort();
        var texts = new ArrayList<String>();
        for (int i = 1; i < count; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1 -> texts.add(in.readUTF());
                case 7, 8, 16, 19, 20 -> in.skipNBytes(2);
                case 15 -> in.skipNBytes(3);
                case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipNBytes(4);
                case 5, 6 -> { in.skipNBytes(8); i++; }
                default -> throw new IOException("unknown constant pool tag " + tag);
            }
        }
        return texts;
    }

    public static void main(String[] args) throws Exception {
        var found = violations(new File(args[0]), args[1]);
        if (!found.isEmpty()) {
            found.forEach(line -> System.err.println("Client-only reference outside the client package: " + line));
            System.exit(1);
        }
        System.out.println("Side check passed for " + args[0]);
    }
}
