package io.github.mystifiedsky.hynexus;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.projectRoots.ProjectJdkTable;
import com.intellij.openapi.roots.ProjectRootManager;
import java.util.Arrays;
import java.util.Objects;

final class ServerJava {
    static JdkFinder resolve(Project project,String manual) {
        var sdk=ReadAction.computeBlocking(() -> ProjectRootManager.getInstance(project).getProjectSdk());
        var homes=ReadAction.computeBlocking(() -> Arrays.stream(ProjectJdkTable.getInstance().getAllJdks())
                .map(j -> j.getHomePath()).filter(Objects::nonNull).toList());
        return JdkFinder.resolve(manual,sdk==null?null:sdk.getHomePath(),homes);
    }
}
