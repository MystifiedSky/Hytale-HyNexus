import io.github.mystifiedsky.hynexus.DevelopmentModel;
import org.gradle.tooling.GradleConnector;
import java.io.File;

class ModelCheck {
    public static void main(String[] args) {
        var base=new File(args[0]).getAbsoluteFile();
        try(var conn=GradleConnector.newConnector().forProjectDirectory(base).connect()) {
            var model=conn.model(DevelopmentModel.class).forTasks("deployHytale")
                .withArguments("--offline","-Pinstance=isolated").get();
            if(model.getSchema()!=1 || !model.getInstance().equals("isolated") ||
                    !model.getOutputJar().isFile() || !model.getServerJar().isFile() ||
                    !new File(model.getDirectory(),"mods/development.jar").isFile() ||
                    !model.getRunNames().contains("alternate")) throw new AssertionError("Gradle model mismatch");
            System.out.println("Tooling API passed for "+model.getRunNames());
        }
    }
}
