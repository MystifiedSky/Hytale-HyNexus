package io.github.mystifiedsky.hynexus;

import com.intellij.execution.process.*;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.util.Key;
import org.gradle.tooling.GradleConnector;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;

@Service(Service.Level.PROJECT)
public final class Servers implements Disposable {
    private final Map<String,Session> sessions = new ConcurrentHashMap<>();
    private static final Pattern PORT = Pattern.compile(Pattern.quote(Bridge.PREFIX)+"(\\d{1,5})");

    List<Session> all() {
        return sessions.values().stream().sorted(Comparator.comparing(s -> s.name())).toList();
    }

    synchronized Session reserve(Workspace model,int port,String key) throws IOException {
        String name=model==null?"@server":model.instance().toLowerCase(Locale.ROOT);
        var old=sessions.get(name);
        if (old!=null && !old.finished) throw new IOException("This instance is already running or building");
        for (var s:sessions.values()) if (!s.finished && s.port==port) throw new IOException("Port already selected by another instance");
        try (var socket=new DatagramSocket(null)) {
            socket.bind(new InetSocketAddress("127.0.0.1",port));
        } catch (SocketException e) { throw new IOException("UDP port "+port+" is unavailable",e); }
        var session=new Session(model,port,key);
        sessions.put(name,session);
        return session;
    }

    @Override public void dispose() {
        for (var s:sessions.values()) {
            s.cancelled=true;
            s.cancel.cancel();
            if (s.live()) s.send("stop");
        }
        sessions.clear();
    }

    static final class Session {
        final Workspace model;
        final int port;
        final String key;
        final org.gradle.tooling.CancellationTokenSource cancel=GradleConnector.newCancellationTokenSource();
        final AtomicBoolean busy=new AtomicBoolean();
        final AtomicBoolean polling=new AtomicBoolean();
        volatile boolean finished,cancelled;
        volatile String phase="Building", bridge="Waiting", result="";
        volatile Bridge.State state=new Bridge.State("Starting",List.of());
        volatile int endpoint;
        volatile Path jdk;
        volatile OSProcessHandler process;
        Session(Workspace model,int port,String key) { this.key=key; this.model=model; this.port=port; }
        // A project server runs its current mods without a HyNexus Gradle workspace.
        String name() { return model==null?"server/":model.instance(); }
        volatile long started;
        private final StringBuilder output=new StringBuilder();
        synchronized String console() { return output.toString(); }
        synchronized void clear() { output.setLength(0); }
        synchronized void append(String text) {
            output.append(text);
            if (output.length()>128000) output.delete(0,output.length()-96000);
        }
        @Override public String toString() { return name()+"  ·  127.0.0.1:"+port; }
        boolean live() { return !finished && process!=null && !process.isProcessTerminated(); }
        void fail(String reason) { phase=reason; finished=true; }

        void build(String task) {
            var base=model.root();
            var connector=GradleConnector.newConnector().forProjectDirectory(base.toFile());
            if (!Files.exists(base.resolve("gradle/wrapper/gradle-wrapper.properties"))) connector.useGradleVersion("9.5.1");
            try (var connection=connector.connect()) {
                var metadata=connection.model(DevelopmentModel.class).forTasks(task).setJavaHome(jdk.toFile())
                        .withCancellationToken(cancel.token()).withArguments("-Pinstance="+model.instance()).get();
                if (metadata.getSchema()!=1 || !model.instance().equals(metadata.getInstance()) ||
                        !metadata.getDirectory().toPath().equals(model.directory()) ||
                        !metadata.getServerJar().toPath().equals(model.game().server()) ||
                        !metadata.getAssets().toPath().equals(model.game().assets()) ||
                        !metadata.getOutputJar().isFile())
                    throw new IllegalStateException("IDE and Gradle development models disagree");
            }
        }

        void attach(OSProcessHandler handler) {
            started=System.nanoTime();
            process=handler;
            phase="Starting";
            handler.addProcessListener(new ProcessListener() {
                private String tail="";
                @Override public synchronized void onTextAvailable(ProcessEvent event,Key outputType) {
                    append(event.getText());
                    if (endpoint!=0 || !ProcessOutputTypes.STDERR.equals(outputType)) return;
                    String text=tail+event.getText();
                    var matcher=PORT.matcher(text);
                    if (matcher.find() && matcher.end()<text.length()) endpoint=Integer.parseInt(matcher.group(1));
                    tail=text.substring(Math.max(0,text.length()-120));
                }
                @Override public void processTerminated(ProcessEvent event) {
                    state=new Bridge.State("Stopped",List.of());
                    bridge="Disconnected";
                    fail((event.getExitCode()==0 ? "Stopped" : "Crashed")+" (exit "+event.getExitCode()+")");
                    cancel.cancel();
                }
            });
            if (cancelled) send("stop");
        }

        void poll() {
            if (!live() || endpoint==0 || !polling.compareAndSet(false,true)) return;
            ApplicationManager.getApplication().executeOnPooledThread(() -> {
                try {
                    var snapshot=Bridge.snapshot(endpoint,key);
                    if (live()) {
                        state=snapshot;
                        phase=snapshot.phase();
                        bridge="Connected";
                    }
                } catch (IOException | RuntimeException e) {
                    if (live()) bridge="Disconnected, retrying";
                } finally { polling.set(false); }
            });
        }

        void send(String command) {
            if (!live() || command.isBlank() || command.length()>1024 || command.chars().anyMatch(Character::isISOControl)) return;
            ApplicationManager.getApplication().executeOnPooledThread(() -> {
                try {
                    var input=process.getProcessInput();
                    if (input==null) throw new IOException();
                    synchronized(input) {
                        input.write((command+"\n").getBytes(StandardCharsets.UTF_8));
                        input.flush();
                    }
                } catch (IOException e) { result="Console unavailable"; }
            });
        }

        void reload() {
            if (model==null || !live() || !phase.equals("Ready") || !busy.compareAndSet(false,true)) return;
            result="Building changes...";
            ApplicationManager.getApplication().executeOnPooledThread(() -> {
                try {
                    build("stageHytaleReload");
                    var digest=MessageDigest.getInstance("SHA-256");
                    try (var stream=Files.newInputStream(model.directory().resolve("reload.jar"))) {
                        stream.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(),digest));
                    }
                    if (live()) result=Bridge.exchange(endpoint,key,"reload "+HexFormat.of().formatHex(digest.digest()));
                } catch (Exception e) {
                    result="Reload failed. Check stageHytaleReload and the server console.";
                } finally { busy.set(false); }
            });
        }
    }
}
