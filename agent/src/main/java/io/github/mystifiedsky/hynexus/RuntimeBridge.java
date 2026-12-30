package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.lang.instrument.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.jar.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class RuntimeBridge {
    private static final String CORE = "com.hypixel.hytale.server.core.";
    private static final Path LIVE = Path.of("mods/development.jar");
    private final Instrumentation vm;
    private final String key;
    private final SecureRandom random = new SecureRandom();
    private Map<String,byte[]> active;

    RuntimeBridge(Instrumentation vm, String key) {
        this.vm = vm;
        this.key = key;
    }

    void start() throws IOException {
        ServerSocket server = new ServerSocket(0,4,InetAddress.getByName("127.0.0.1"));
        System.err.println(Bridge.PREFIX+server.getLocalPort());
        Thread.ofPlatform().daemon().name("HyNexus development bridge").start(() -> {
            while (!server.isClosed()) {
                try (Socket client = server.accept()) {
                    client.setSoTimeout(2000);
                    serve(client);
                } catch (IOException ignored) { /* disconnected or invalid client */ }
            }
        });
    }

    private void serve(Socket socket) throws IOException {
        var in = new DataInputStream(socket.getInputStream());
        var out = new DataOutputStream(socket.getOutputStream());
        byte[] nonce = new byte[32], proof = new byte[32];
        random.nextBytes(nonce);
        out.write(nonce);
        String request = in.readUTF();
        in.readFully(proof);
        if (!MessageDigest.isEqual(proof,Bridge.sign(key,nonce,("request "+request).getBytes(UTF_8)))) return;
        String result;
        try {
            if (request.equals("snapshot")) result = snapshot();
            else if (request.matches("reload [0-9a-f]{64}")) result = reload(request.substring(7));
            else result = "Unknown request";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            result = request.equals("snapshot") ? "Unsupported" : "Restart required ("+e.getClass().getSimpleName()+")";
        } catch (Exception e) { result = "Reload failed ("+e.getClass().getSimpleName()+")"; }
        byte[] reply = result.getBytes(UTF_8);
        if (reply.length>Bridge.LIMIT) throw new IOException("Too many commands");
        out.writeInt(reply.length);
        out.write(reply);
        out.write(Bridge.sign(key,proof,reply));
    }

    private String snapshot() throws ReflectiveOperationException {
        Class<?> server = null;
        for (var type : vm.getAllLoadedClasses()) {
            if (type.getName().equals(CORE+"HytaleServer")) { server = type; break; }
        }
        if (server==null) return "Starting";
        Object running = server.getMethod("get").invoke(null);
        if (running==null) return "Starting";
        if ((boolean)server.getMethod("isShuttingDown").invoke(running)) return "Stopping";
        if (!(boolean)server.getMethod("isBooted").invoke(running)) return "Starting";
        var manager = Class.forName(CORE+"command.system.CommandManager",false,server.getClassLoader());
        var command = Class.forName(CORE+"command.system.AbstractCommand",false,server.getClassLoader());
        var current = manager.getMethod("get").invoke(null);
        var roots = (Map<?,?>)manager.getMethod("getCommandRegistration").invoke(current);
        Set<String> names = new TreeSet<>();
        collect(command,roots,"",names,0);
        return "Ready\n"+String.join("\n",names);
    }

    private void collect(Class<?> type, Map<?,?> map, String parent, Set<String> names, int depth)
            throws ReflectiveOperationException {
        if (depth>6 || map==null) return;
        for (Object entry : new HashSet<>(map.values())) {
            if (entry==null || names.size()>=2000) continue;
            Object name = type.getMethod("getName").invoke(entry);
            if (!(name instanceof String word) || !word.matches("[a-zA-Z0-9_:.?-]{1,64}")) continue;
            String path = parent+word;
            if (!names.add(path)) continue;
            if (type.getMethod("getAliases").invoke(entry) instanceof Collection<?> aliases)
                for (Object alias : aliases) if (alias instanceof String a && a.matches("[a-zA-Z0-9_:.?-]{1,64}"))
                    names.add(parent+a);
            collect(type,(Map<?,?>)type.getMethod("getSubCommands").invoke(entry),path+" ",names,depth+1);
        }
    }

    private static Map<String,byte[]> content(Path path) throws IOException {
        Map<String,byte[]> entries = new HashMap<>();
        int left = 64*1024*1024;
        try (JarFile jar = new JarFile(path.toFile())) {
            for (var it=jar.entries();it.hasMoreElements();) {
                var e=it.nextElement();
                if (e.isDirectory()) continue;
                try (var stream=jar.getInputStream(e)) {
                    byte[] bytes=stream.readNBytes(Math.min(8*1024*1024,left)+1);
                    left-=bytes.length;
                    if (left<0 || bytes.length>8*1024*1024 || entries.size()>20000 ||
                            entries.put(e.getName(),bytes)!=null) throw new IOException("Unsupported archive");
                }
            }
        }
        return entries;
    }

    private String reload(String digest) throws Exception {
        if (!vm.isRedefineClassesSupported()) return "Restart required (VM cannot redefine classes)";
        Path stage=Path.of("reload.jar");
        if (!Files.isRegularFile(stage,LinkOption.NOFOLLOW_LINKS) || Files.size(stage)>64*1024*1024)
            return "Missing or oversized staged plugin";
        var sha=MessageDigest.getInstance("SHA-256");
        try (var stream=Files.newInputStream(stage)) {
            stream.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(),sha));
        }
        if (!HexFormat.of().formatHex(sha.digest()).equals(digest)) return "Staged file changed";
        if (active==null) active=content(LIVE);
        var next=content(stage);
        if (!active.keySet().equals(next.keySet())) return "Restart required (added or removed files)";
        var changes=new HashMap<String,byte[]>();
        for (var e:next.entrySet()) {
            String path=e.getKey();
            if (Arrays.equals(active.get(path),e.getValue())) continue;
            if (!path.endsWith(".class")) return "Restart required (resources changed)";
            changes.put(path.substring(0,path.length()-6).replace('/','.'),e.getValue());
        }
        if (changes.isEmpty()) return "No changes";
        List<ClassDefinition> defs=new ArrayList<>();
        for (Class<?> c:vm.getAllLoadedClasses()) {
            if (!changes.containsKey(c.getName())) continue;
            var source=c.getProtectionDomain().getCodeSource();
            if (source!=null && "file".equals(source.getLocation().getProtocol()) &&
                    Files.isSameFile(Path.of(source.getLocation().toURI()),LIVE) && vm.isModifiableClass(c))
                defs.add(new ClassDefinition(c,changes.remove(c.getName())));
        }
        if (!changes.isEmpty()) return "Restart required (classes unavailable in development plugin)";
        vm.redefineClasses(defs.toArray(ClassDefinition[]::new));
        active=next;
        return "Reloaded "+defs.size()+(defs.size()==1?" class":" classes");
    }
}
