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
import java.awt.GridLayout;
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
        private String instance = "local";
        private int port = 5520;
        Config(Project project, ConfigurationFactory factory) {
            super(project,factory,"Hytale");
        }
        @Override public void readExternal(Element e) throws InvalidDataException {
            super.readExternal(e);
            instance = e.getAttributeValue("instance","local");
            port = Integer.parseInt(e.getAttributeValue("port","5520"));
        }
        @Override public void writeExternal(Element e) throws WriteExternalException {
            super.writeExternal(e);
            e.setAttribute("instance",instance);
            e.setAttribute("port",Integer.toString(port));
        }
        @Override public SettingsEditor<Config> getConfigurationEditor() {
            return new SettingsEditor<>() {
                final JTextField name = new JTextField();
                final JSpinner number = new JSpinner(new SpinnerNumberModel(5520,1024,65535,1));
                protected void resetEditorFrom(Config config) {
                    name.setText(config.instance);
                    number.setValue(config.port);
                }
                protected void applyEditorTo(Config config) throws ConfigurationException {
                    if (!name.getText().matches("[a-zA-Z][a-zA-Z0-9_-]{0,39}"))
                        throw new ConfigurationException("Start with a letter and use letters, digits, underscores or hyphens");
                    config.instance = name.getText();
                    config.port = (int)number.getValue();
                }
                protected JComponent createEditor() {
                    var panel = new JPanel(new GridLayout(2,2,8,8));
                    panel.add(new JLabel("Instance"));
                    panel.add(name);
                    panel.add(new JLabel("Loopback UDP port"));
                    panel.add(number);
                    return panel;
                }
            };
        }
        @Override public RunProfileState getState(Executor executor, ExecutionEnvironment env) throws ExecutionException {
            Project project = getProject();
            if (project.getBasePath()==null) throw new ExecutionException("Open a Gradle project");
            Path base = Path.of(project.getBasePath());
            return new JavaCommandLineState(env) {
                private final String key=Bridge.key();
                private Workspace workspace;
                @Override protected boolean isReadActionRequired() { return false; }
                @Override protected JavaParameters createJavaParameters() throws ExecutionException {
                    var sdk = ReadAction.computeBlocking(() -> ProjectRootManager.getInstance(project).getProjectSdk());
                    if (sdk == null) throw new ExecutionException("Select a Java 25 project SDK");
                    try {
                        var source = new Workspace(base,instance,Installation.discover());
                        workspace = new Workspace(base,instance,new ServerFiles(source).selected());
                        var model = workspace;
                        var args = model.arguments(port);
                        var params = new JavaParameters();
                        params.setJdk(sdk);
                        var plugin=Path.of(com.intellij.util.PathUtil.getJarPathForClass(ServerType.class)).getParent().getParent();
                        var agent=plugin.resolve("runtime/agent-"+HyNexusVersion.VALUE+".jar");
                        if (!Files.isRegularFile(agent)) throw new ExecutionException("Missing HyNexus runtime agent. Reinstall the plugin ZIP.");
                        params.getVMParametersList().add("-javaagent:"+agent+"=ide");
                        params.addEnv("HYNEXUS_SESSION",key);
                        params.setJarPath(model.game().server().toString());
                        params.setWorkingDirectory(model.directory().toString());
                        params.getProgramParametersList().addAll(args.subList(2,args.size()));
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
                            session.build("deployHytale");
                        } catch (Exception e) { error.set(e); }
                    };
                    if (ApplicationManager.getApplication().isDispatchThread())
                        ProgressManager.getInstance().runProcessWithProgressSynchronously(deploy,"Deploy Hytale Plugin",false,project);
                    else deploy.run();
                    var session=reserved.get();
                    if (error.get()!=null) {
                        if (session!=null) session.fail("Build failed");
                        String message=error.get() instanceof java.io.IOException ? error.get().getMessage() :
                                "Deployment failed. Run deployHytale for details.";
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
