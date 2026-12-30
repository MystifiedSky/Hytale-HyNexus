package io.github.mystifiedsky.hynexus;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.wm.*;
import com.intellij.ui.components.*;
import com.intellij.ui.content.ContentFactory;
import java.awt.BorderLayout;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import javax.swing.*;

public final class Toolbox implements ToolWindowFactory {
    public void createToolWindowContent(Project project, ToolWindow window) {
        var panel = new JPanel(new BorderLayout(6,6));
        panel.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
        var controls = new JPanel(new BorderLayout(4,4));
        var source = new JComboBox<>(new String[]{"Game assets","Server API"});
        var query = new JBTextField();
        query.getEmptyText().setText("Search paths or class names");
        var search = new JButton("Search");
        var create = new JButton("Create plugin in project...");
        controls.add(source, BorderLayout.NORTH);
        controls.add(query, BorderLayout.CENTER);
        controls.add(search, BorderLayout.EAST);
        var output = new JBTextArea();
        output.setLineWrap(true);
        output.setWrapStyleWord(true);
        output.setEditable(false);
        panel.add(controls, BorderLayout.NORTH);
        panel.add(new JBScrollPane(output), BorderLayout.CENTER);
        panel.add(create, BorderLayout.SOUTH);
        class Worker {
            void run(Callable<String> job) {
                search.setEnabled(false);
                create.setEnabled(false);
                output.setText("Working...");
                ApplicationManager.getApplication().executeOnPooledThread(() -> {
                    String result;
                    try { result = job.call(); }
                    catch (Exception e) { result = "Could not complete request\n" + e.getMessage(); }
                    String message = result;
                    ApplicationManager.getApplication().invokeLater(() -> {
                        if (project.isDisposed()) return;
                        output.setText(message);
                        output.setCaretPosition(0);
                        search.setEnabled(true);
                        create.setEnabled(project.getBasePath() != null);
                    });
                });
            }
        }
        var worker = new Worker();
        search.addActionListener(event -> {
            boolean api = source.getSelectedIndex() == 1;
            String term = query.getText().strip();
            worker.run(() -> {
                var hits = Installation.discover().search(api,term);
                return hits.isEmpty() ? "No results" : "Showing first " + hits.size() + " matches\n\n" + String.join("\n",hits);
            });
        });
        query.addActionListener(event -> search.doClick());
        create.addActionListener(event -> {
            String name = Messages.showInputDialog(project,"New subdirectory and class name","HyNexus",null);
            if (name == null) return;
            String[] choices = {"Java","Kotlin"};
            int language = Messages.showDialog(project,"Select the plugin language","HyNexus",choices,0,null);
            if (language < 0) return;
            String base = project.getBasePath();
            worker.run(() -> {
                Path dir = Path.of(base).resolve(name);
                Scaffold.create(dir,name,language==1);
                com.intellij.openapi.vfs.LocalFileSystem.getInstance().refreshAndFindFileByNioFile(dir);
                return "Created " + dir + "\nSet HYNEXUS_SOURCE to your HyNexus checkout. Open the folder as a Gradle project and run deployHytale with Java 25.";
            });
        });
        window.getContentManager().addContent(ContentFactory.getInstance().createContent(panel,"Explorer",false));
        new ServerPanel(project,window);
        new Designer(project,window);
        worker.run(() -> "Local Hytale installation\n" + Installation.discover().home() +
                "\n\nSearch the installed archives. Results are limited to 100 entries.");
    }
}
