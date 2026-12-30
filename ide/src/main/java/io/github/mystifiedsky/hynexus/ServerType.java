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
import org.gradle.tooling.GradleConnector;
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
                @Override protected boolean isReadActionRequired() { return false; }
                @Override protected JavaParameters createJavaParameters() throws ExecutionException {
                    var sdk = ReadAction.computeBlocking(() -> ProjectRootManager.getInstance(project).getProjectSdk());
                    if (sdk == null) throw new ExecutionException("Select a Java 25 project SDK");
                    try {
                        var model = new Workspace(base,instance,Installation.discover());
                        var args = model.arguments(port);
                        var params = new JavaParameters();
                        params.setJdk(sdk);
                        params.setJarPath(model.game().server().toString());
                        params.setWorkingDirectory(model.directory().toString());
                        params.getProgramParametersList().addAll(args.subList(2,args.size()));
                        return params;
                    } catch (RuntimeException e) { throw new ExecutionException(e); }
                }
                @Override protected OSProcessHandler startProcess() throws ExecutionException {
                    var error = new AtomicReference<Exception>();
                    Runnable deploy = () -> {
                        try {
                            var params = getJavaParameters();
                            var connector = GradleConnector.newConnector().forProjectDirectory(base.toFile());
                            if (!base.resolve("gradle/wrapper/gradle-wrapper.properties").toFile().exists())
                                connector.useGradleVersion("9.5.1");
                            try (var connection = connector.connect()) {
                                connection.newBuild().forTasks("deployHytale")
                                        .setJavaHome(Path.of(params.getJdk().getHomePath()).toFile())
                                        .withArguments("-Pinstance="+instance).run();
                            }
                        } catch (Exception e) { error.set(e); }
                    };
                    if (ApplicationManager.getApplication().isDispatchThread())
                        ProgressManager.getInstance().runProcessWithProgressSynchronously(deploy,"Deploy Hytale Plugin",false,project);
                    else deploy.run();
                    if (error.get()!=null) throw new ExecutionException("Gradle deployment failed. Run deployHytale for details.",error.get());
                    return super.startProcess();
                }
            };
        }
    }
}
