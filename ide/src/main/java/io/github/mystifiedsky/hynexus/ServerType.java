package io.github.mystifiedsky.hynexus;

import com.intellij.execution.*;
import com.intellij.execution.configurations.*;
import com.intellij.execution.process.OSProcessHandler;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.options.*;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectRootManager;
import com.intellij.openapi.util.*;
import java.nio.file.Files;
import org.jdom.Element;

import javax.swing.*;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

public final class ServerType extends ConfigurationTypeBase {
    public ServerType() {
        super("HyNexusServer","Hytale Development Server","Deploy and start a local Hytale server",
                NotNullLazyValue.createValue(() -> IconLoader.getIcon("/icons/hynexus.svg",ServerType.class)));
        addFactory(new ConfigurationFactory(this) {
            @Override public String getId() { return "HyNexusServer"; }
            @Override public RunConfiguration createTemplateConfiguration(Project project) {
                return new Config(project,this);
            }
        });
    }

    static final class Config extends RunConfigurationBase<RunConfigurationOptions> implements ModuleRunProfile {
        @Override public com.intellij.openapi.module.Module[] getModules() {
            return com.intellij.openapi.module.ModuleManager.getInstance(getProject()).getModules();
        }
        @Override public boolean isBuildBeforeLaunchAddedByDefault() { return false; }
        String instance = "local";
        int port = 5520;
        boolean projectFolder;
        int heap;
        ServerSettings.Options options=new ServerSettings.Options();
        static boolean hasServer(Path server) {
            return Files.isRegularFile(server.resolve("HytaleServer.jar")) && Files.isRegularFile(server.resolve("Assets.zip"));
        }
        Config(Project project, ConfigurationFactory factory) {
            super(project,factory,"Hytale");
        }
        @Override public void readExternal(Element e) throws InvalidDataException {
            super.readExternal(e);
            var child=e.getChild("hynexus");
            if (child!=null) options=com.intellij.util.xmlb.XmlSerializer.deserialize(child,ServerSettings.Options.class);
            projectFolder=Boolean.parseBoolean(e.getAttributeValue("projectFolder","false"));
            heap=Integer.parseInt(e.getAttributeValue("heap","0"));
            instance = e.getAttributeValue("instance","local");
            port = Integer.parseInt(e.getAttributeValue("port","5520"));
        }
        @Override public void writeExternal(Element e) throws WriteExternalException {
            super.writeExternal(e);
            var child=new Element("hynexus");
            com.intellij.util.xmlb.XmlSerializer.serializeInto(options,child);
            e.removeChildren("hynexus");
            e.addContent(child);
            e.setAttribute("projectFolder",Boolean.toString(projectFolder));
            e.setAttribute("heap",Integer.toString(heap));
            e.setAttribute("instance",instance);
            e.setAttribute("port",Integer.toString(port));
        }
        @Override public SettingsEditor<Config> getConfigurationEditor() {
            return new SettingsEditor<>() {
                final ServerSettings.Form form=new ServerSettings.Form();
                protected void resetEditorFrom(Config c) { form.reset(c); }
                protected void applyEditorTo(Config c) throws ConfigurationException { form.apply(c); }
                protected JComponent createEditor() { return form.scroll(); }
            };
        }
        @Override public RunProfileState getState(Executor executor, ExecutionEnvironment env) throws ExecutionException {
            Project project = getProject();
            if (project.getBasePath()==null) throw new ExecutionException("Open a Gradle project");
            if (!com.intellij.ide.impl.TrustedProjects.isTrusted(project)) throw new ExecutionException("Trust the project before launching a server");
            var opts=options;
            Path base = Path.of(project.getBasePath());
            return new JavaCommandLineState(env) {
                private final String key=Bridge.key();
                private Workspace workspace;
                @Override protected boolean isReadActionRequired() { return false; }
                @Override protected JavaParameters createJavaParameters() throws ExecutionException {
                    var sdk = ReadAction.computeBlocking(() -> ProjectRootManager.getInstance(project).getProjectSdk());
                    if (!opts.javaPath.isBlank()) {
                        Path exe=Path.of(opts.javaPath);
                        if (!Files.isRegularFile(exe) || !exe.getFileName().toString().matches("(?i)java([.]exe)?")
                                || !exe.getParent().getFileName().toString().equalsIgnoreCase("bin"))
                            throw new ExecutionException("Choose a JDK 25 bin/java executable");
                        sdk=com.intellij.openapi.projectRoots.JavaSdk.getInstance().createJdk("HyNexus JDK",exe.getParent().getParent().toString(),false);
                    }
                    if (sdk == null) throw new ExecutionException("Select a Java 25 project SDK");
                    try {
                        Path directory, jar;
                        java.util.List<String> args;
                        if (projectFolder) {
                            directory=ModInstaller.directory(base,opts.folder);
                            if (!hasServer(directory)) throw new java.io.IOException("Expected HytaleServer.jar and Assets.zip in "+directory);
                            jar=directory.resolve("HytaleServer.jar");
                            args=java.util.List.of("--assets",directory.resolve("Assets.zip").toString());
                        } else {
                            var source = new Workspace(base,instance,Installation.discover());
                            workspace = new Workspace(base,instance,new ServerFiles(source).selected());
                            directory=workspace.directory();
                            jar=workspace.game().server();
                            args=java.util.List.of("--assets",workspace.game().assets().toString());
                        }
                        var params = new JavaParameters();
                        params.setJdk(sdk);
                        var plugin=Path.of(com.intellij.util.PathUtil.getJarPathForClass(ServerType.class)).getParent().getParent();
                        var agent=plugin.resolve("runtime/agent-"+HyNexusVersion.VALUE+".jar");
                        if (!Files.isRegularFile(agent)) throw new ExecutionException("Missing HyNexus runtime agent. Reinstall the plugin ZIP.");
                        params.getVMParametersList().add("-javaagent:"+agent+"=ide");
                        params.addEnv("HYNEXUS_SESSION",key);
                        if (opts.min>0) params.getVMParametersList().add("-Xms"+opts.min+"G");
                        params.getVMParametersList().addParametersString(opts.vm);
                        if (heap>0) params.getVMParametersList().add("-Xmx"+heap+"G");
                        params.setJarPath(jar.toString());
                        params.setWorkingDirectory(directory.toString());
                        var program=params.getProgramParametersList();
                        program.addAll(args);
                        program.addAll("--bind","127.0.0.1:"+port,"--auth-mode",opts.auth(projectFolder),"--disable-sentry");
                        if (opts.op) program.add("--allow-op");
                        if (opts.early) program.add("--accept-early-plugins");
                        if (opts.backup) program.addAll("--backup","--backup-dir",directory.resolve("backups").toString(),
                                "--backup-frequency",Integer.toString(opts.frequency));
                        for (String arg:com.intellij.util.execution.ParametersListUtil.parse(opts.args)) {
                            if (arg.matches("(?i)(-b.*|--(bind|auth-mode|assets)(=.*)?)"))
                                throw new ExecutionException("Use the dedicated server path and network settings");
                            program.add(arg);
                        }
                        return params;
                    } catch (RuntimeException | java.io.IOException e) { throw new ExecutionException(e); }
                }
                @Override protected OSProcessHandler startProcess() throws ExecutionException {
                    var error = new AtomicReference<Exception>();
                    var reserved = new AtomicReference<Servers.Session>();
                    Runnable deploy = () -> {
                        try {
                            var params = getJavaParameters();
                            var session=project.getService(Servers.class).reserve(workspace,port,key);
                            reserved.set(session);
                            session.jdk=Path.of(params.getJdk().getHomePath());
                            session.options=opts;
                            if (!projectFolder) session.build("deployHytale");
                            else if (opts.deploy) session.install(base,Path.of(params.getWorkingDirectory()));
                        } catch (Exception e) { error.set(e); }
                    };
                    if (ApplicationManager.getApplication().isDispatchThread())
                        ProgressManager.getInstance().runProcessWithProgressSynchronously(deploy,"Prepare Hytale Server",false,project);
                    else deploy.run();
                    var session=reserved.get();
                    if (error.get()!=null) {
                        String message=error.get() instanceof java.io.IOException ? error.get().getMessage() :
                                projectFolder?"Mod build failed. Check the Gradle archive task and HyNexus Console.":"Deployment failed. Run deployHytale for details.";
                        if (session!=null) {
                            session.result=message;
                            session.append(message+"\n");
                            session.fail("Build failed");
                        }
                        throw new ExecutionException(message,error.get());
                    }
                    try {
                        if (session==null || session.cancelled) throw new ExecutionException("Launch cancelled");
                        var handler=super.startProcess();
                        session.attach(handler);
                        return handler;
                    } catch (ExecutionException | RuntimeException ex) {
                        if (session!=null) session.fail("Launch failed");
                        throw ex;
                    }
                }
            };
        }
    }
}
