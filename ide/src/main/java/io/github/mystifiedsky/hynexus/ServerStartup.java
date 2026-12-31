package io.github.mystifiedsky.hynexus;

import com.intellij.execution.RunManager;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.startup.ProjectActivity;
import java.nio.file.Path;
import kotlin.Unit;
import kotlin.coroutines.Continuation;

/** Register a local configuration once, without changing an existing toolbar selection. */
public final class ServerStartup implements ProjectActivity {
    @Override public Object execute(Project project, Continuation<? super Unit> continuation) {
        if (project.getBasePath()==null) return Unit.INSTANCE;
        var app=ApplicationManager.getApplication();
        var root=Path.of(project.getBasePath());
        app.executeOnPooledThread(() -> {
            if (!ServerType.Config.hasServer(root.resolve("server"))) return;
            app.invokeLater(() -> {
                if (project.isDisposed() || !com.intellij.ide.trustedProjects.TrustedProjects.isProjectTrusted(project)) return;
                var props=com.intellij.ide.util.PropertiesComponent.getInstance(project);
                if (props.getBoolean("hynexus.server.registered")) return;
                var manager=RunManager.getInstance(project);
                if (ServerSettings.find(project,true)==null) {
                    var config=ServerSettings.create(project,true);
                    manager.addConfiguration(config);
                    if (manager.getSelectedConfiguration()==null) manager.setSelectedConfiguration(config);
                }
                props.setValue("hynexus.server.registered",true);
            });
        });
        return Unit.INSTANCE;
    }
}
