package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import static java.nio.charset.StandardCharsets.UTF_8;

/** One bounded local exchange per poll. Never send the session key to a port from console output. */
public final class Bridge {
    private Bridge() {}
    public static final String PREFIX = "HyNexus bridge v2 listening on ";
    public static final int LIMIT = 512 * 1024;

    public static byte[] sign(String key, byte[] nonce, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(UTF_8),"HmacSHA256"));
            mac.update(nonce);
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    public static String key() {
        byte[] value = new byte[32];
        new SecureRandom().nextBytes(value);
        return HexFormat.of().formatHex(value);
    }

    public static String exchange(int port, String key, String request) throws IOException {
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1",port),1500);
            socket.setSoTimeout(request.startsWith("reload ") ? 15000 : 3500);
            var in = new DataInputStream(socket.getInputStream());
            var out = new DataOutputStream(socket.getOutputStream());
            byte[] nonce = new byte[32];
            in.readFully(nonce);
            byte[] proof = sign(key,nonce,("request "+request).getBytes(UTF_8));
            out.writeUTF(request);
            out.write(proof);
            int size = in.readInt();
            if (size < 0 || size > LIMIT) throw new IOException("Bad bridge frame");
            byte[] reply = new byte[size], signature = new byte[32];
            in.readFully(reply);
            in.readFully(signature);
            if (!MessageDigest.isEqual(sign(key,proof,reply),signature)) throw new IOException("Invalid response");
            return new String(reply,UTF_8);
        }
    }

    public record State(String phase, List<String> commands) {
        public List<String> suggest(String input) {
            String prefix = input.stripLeading().replaceFirst("^/","").toLowerCase(Locale.ROOT);
            return commands.stream().filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).limit(40).toList();
        }
    }

    public static State snapshot(int port,String key) throws IOException {
        var lines = exchange(port,key,"snapshot").lines().toList();
        if (lines.isEmpty() || !Set.of("Starting","Ready","Stopping","Unsupported").contains(lines.getFirst()))
            throw new IOException("Unsupported bridge response");
        return new State(lines.getFirst(),lines.subList(1,lines.size()));
    }
}
