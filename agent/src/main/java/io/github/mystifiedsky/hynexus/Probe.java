package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.lang.instrument.Instrumentation;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

public final class Probe {
    private static InstanceLock lease;
    public static void premain(String port, Instrumentation vm) throws IOException {
        lease=new InstanceLock(java.nio.file.Path.of("."));
        if ("lock".equals(port)) return;
        String token = System.getenv("HYNEXUS_SESSION");
        if (token == null || token.length() < 32) throw new IllegalStateException("Missing development session key");
        if ("ide".equals(port)) {
            new RuntimeBridge(vm,token).start();
            return;
        }
        var server = new ServerSocket(Integer.parseInt(port), 4, InetAddress.getByName("127.0.0.1"));
        System.err.println("HyNexus probe listening on " + server.getLocalPort());
        Thread.ofPlatform().daemon().name("HyNexus status").start(() -> {
            while (!server.isClosed()) {
                try (Socket client = server.accept()) {
                    client.setSoTimeout(1500);
                    var input = new DataInputStream(client.getInputStream());
                    byte[] expected = ("HN1 " + token + "\n").getBytes(StandardCharsets.UTF_8);
                    if (!MessageDigest.isEqual(expected,input.readNBytes(expected.length))) continue;
                    long loaded = Arrays.stream(vm.getAllLoadedClasses())
                            .filter(c -> c.getName().startsWith("com.hypixel.hytale.")).count();
                    client.getOutputStream().write(("{\"protocol\":1,\"hytaleClasses\":" + loaded +
                            ",\"uptimeMillis\":" + java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime() +
                            "}\n").getBytes(StandardCharsets.UTF_8));
                } catch (IOException ignored) { /* timeout or disconnect */ }
            }
        });
    }
}
