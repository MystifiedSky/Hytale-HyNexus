package io.github.mystifiedsky.hynexus;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.ui.components.*;
import com.intellij.ui.content.*;
import com.intellij.openapi.wm.ToolWindow;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.*;

final class ServerPanel {
    private final Servers service;
    private final JButton manage=new JButton("Manage...");
    private final JButton check=new JButton("Check update");
    private final JLabel maintenance=new JLabel();
    private final JComboBox<Servers.Session> instances=new JComboBox<>();
    private final JLabel phase=new JLabel(), connection=new JLabel();
    private final JBTextArea result=new JBTextArea(2,20);
    private final JBTextField query=new JBTextField();
    private final JBList<String> matches=new JBList<>();
    private final JButton stop=new JButton("Stop"),reload=new JButton("Build and reload"),send=new JButton("Send");
    private List<String> shown=List.of();
    private Servers.Session selected() { return (Servers.Session)instances.getSelectedItem(); }

    ServerPanel(Project project,ToolWindow window) {
        service=project.getService(Servers.class);
        JPanel panel=new JPanel(new BorderLayout(6,6));
        panel.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
        JPanel info=new JPanel(new GridLayout(0,1,4,4));
        info.add(instances);
        info.add(phase);
        info.add(connection);
        JPanel buttons=new JPanel(new GridLayout(1,2,4,4));
        buttons.add(reload);
        buttons.add(stop);
        var maintenanceBar=new JPanel(new GridLayout(1,2,4,4));
        maintenanceBar.add(manage);
        maintenanceBar.add(check);
        maintenance.putClientProperty("html.disable", Boolean.TRUE);
        manage.addActionListener(e -> manage(project));
        check.addActionListener(e -> {
            var s=selected();
            if (s!=null && s.live()) s.send("update check");
        });
        info.add(buttons);
        info.add(maintenanceBar);
        result.setRows(1);
        result.setEditable(false);
        result.setLineWrap(true);
        result.setWrapStyleWord(true);
        result.setOpaque(false);
        var top=new JPanel(new BorderLayout(4,6));
        top.add(info,BorderLayout.NORTH);
        top.add(result,BorderLayout.CENTER);
        query.getEmptyText().setText("Command or prefix");
        var entry=new JPanel(new BorderLayout(4,4));
        entry.add(query,BorderLayout.CENTER);
        entry.add(send,BorderLayout.EAST);
        top.add(entry,BorderLayout.SOUTH);
        panel.add(top,BorderLayout.NORTH);
        panel.add(new JBScrollPane(matches),BorderLayout.CENTER);
        maintenance.setText("Double-click to complete. See Run or Debug for output.");
        panel.add(maintenance,BorderLayout.SOUTH);
        instances.addActionListener(e -> { query.setText(""); refresh(false); });
        stop.addActionListener(e -> { var s=selected(); if(s!=null) s.send("stop"); });
        reload.addActionListener(e -> {
            var s=selected();
            if(s!=null) {
                com.intellij.openapi.application.ApplicationManager.getApplication().invokeLater(() -> {
                    if (project.isDisposed() || !s.live()) return;
                    com.intellij.openapi.fileEditor.FileDocumentManager.getInstance().saveAllDocuments();
                    s.reload();
                });
            }
        });
        query.addActionListener(e -> send.doClick());
        send.addActionListener(e -> {
            var s=selected();
            String command=query.getText().strip().replaceFirst("^/","");
            if (s==null || command.isEmpty()) return;
            if (!command.equals("help") && Messages.showYesNoDialog(project,
                    "Send the entered command to "+s.model.instance()+"?","HyNexus Server Command",
                    Messages.getQuestionIcon())!=Messages.YES) return;
            s.send(command);
            query.setText("");
        });
        query.getDocument().addDocumentListener(new DocumentListener() {
            public void changedUpdate(DocumentEvent e) { suggest(); }
            public void insertUpdate(DocumentEvent e) { suggest(); }
            public void removeUpdate(DocumentEvent e) { suggest(); }
        });
        matches.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount()==2 && matches.getSelectedValue()!=null) complete(matches.getSelectedValue());
            }
        });
        query.setFocusTraversalKeysEnabled(false);
        query.addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode()==KeyEvent.VK_TAB) {
                    if (!shown.isEmpty() && !e.isShiftDown()) complete(shown.getFirst());
                    else if (e.isShiftDown()) query.transferFocusBackward();
                    else query.transferFocus();
                    e.consume();
                }
            }
        });
        Content content=ContentFactory.getInstance().createContent(panel,"Servers",false);
        Timer timer=new Timer(2000,e -> { if (panel.isShowing()) refresh(true); });
        content.setDisposer(timer::stop);
        window.getContentManager().addContent(content);
        refresh(true);
        timer.start();
    }

    private void manage(Project project) {
        if (project.getBasePath()==null) return;
        var selected=selected();
        String instance=Messages.showInputDialog(project,"Development instance name","Manage Hytale Files",null,
                selected==null?"local":selected.model.instance(),null);
        if (instance==null) return;
        if (!instance.matches("[a-zA-Z][a-zA-Z0-9_-]{0,39}")) {
            Messages.showErrorDialog(project,"Choose a valid server instance name.","HyNexus");return;
        }
        int action=Messages.showDialog(project,"Inspect a local release, back up a stopped instance, or copy the current game files.",
                "Manage "+instance,new String[]{"Compare versions","Back up","Import release","Cancel"},0,null);
        if (action<0 || action>=3) return;
        if (action==2 && Messages.showYesNoDialog(project,
                "Copy the current local game JAR and assets into "+instance+"? This selects a private release for future starts. "
                +"Existing world data will be backed up. Do not use this to downgrade a world.",
                "Import Hytale Release",Messages.getWarningIcon())!=Messages.YES) return;
        var root=java.nio.file.Path.of(project.getBasePath());
        manage.setEnabled(false);
        maintenance.setText("Working on "+instance+"...");
        var app=com.intellij.openapi.application.ApplicationManager.getApplication();
        app.executeOnPooledThread(() -> {
            String message;
            try {
                var files=new ServerFiles(new Workspace(root,instance,Installation.discover()));
                message=switch (action) {
                    case 0 -> files.plan();
                    case 1 -> "Private backup saved in "+files.backup().getParent();
                    default -> "Selected release "+files.install()+". Refresh Gradle before launch.";
                };
            } catch (Exception ex) {message="Unable to finish. "+ex.getMessage();}
            String outcome=message;
            app.invokeLater(() -> {
                if (project.isDisposed()) return;
                manage.setEnabled(true);
                maintenance.setText(instance+"  -  "+outcome);
                Messages.showInfoMessage(project,outcome,"HyNexus Files");
            });
        });
    }

    private void complete(String value) { query.setText(value+" "); query.requestFocusInWindow(); }
    private void suggest() {
        var s=selected();
        List<String> items=s!=null && s.live()?s.state.suggest(query.getText()):List.of();
        if (!shown.equals(items)) { shown=items;matches.setListData(items.toArray(String[]::new)); }
    }

    private void refresh(boolean poll) {
        if (poll) {
            var all=service.all();
            var previous=selected();
            if (instances.getItemCount()!=all.size() || all.stream().anyMatch(s ->
                    ((DefaultComboBoxModel<?>)instances.getModel()).getIndexOf(s)<0)) {
                instances.setModel(new DefaultComboBoxModel<>(all.toArray(Servers.Session[]::new)));
                if (previous!=null) all.stream().filter(s -> s.model.instance().equals(previous.model.instance()))
                        .findFirst().ifPresent(instances::setSelectedItem);
            }
        }
        var s=selected();
        boolean live=s!=null && s.live();
        if (poll && live) s.poll();
        phase.setText(s==null ? "Start a Hytale configuration with Run or Debug." : s.phase);
        connection.setText(s==null ? "" : "Bridge  ·  "+s.bridge+"  ·  "+s.state.commands().size()+" command paths");
        result.setText(s==null?"":s.result);
        stop.setEnabled(live);
        check.setEnabled(live && s.phase.equals("Ready"));
        send.setEnabled(live);
        query.setEnabled(live);
        reload.setEnabled(live && s.phase.equals("Ready") && s.bridge.equals("Connected") && !s.busy.get());
        suggest();
    }
}
