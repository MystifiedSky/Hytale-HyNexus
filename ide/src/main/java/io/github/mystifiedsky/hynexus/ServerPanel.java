package io.github.mystifiedsky.hynexus;

import com.intellij.openapi.project.Project;
import com.intellij.execution.*;
import com.intellij.execution.executors.*;
import com.intellij.openapi.roots.ProjectRootManager;
import com.intellij.ui.JBColor;
import com.intellij.util.ui.JBUI;
import com.intellij.icons.AllIcons;
import java.nio.file.Path;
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
    private final JButton manage=new JButton("Files...");
    private final JButton check=new JButton("Check update");
    private final JLabel maintenance=new JLabel();
    private final JComboBox<Servers.Session> instances=new JComboBox<>();
    private final JLabel phase=new JLabel(), connection=new JLabel();
    private final JBTextArea result=new JBTextArea(2,20);
    private final JBTextField query=new JBTextField();
    private final JBList<String> matches=new JBList<>();
    private final JBScrollPane completions=new JBScrollPane(matches);
    private final JButton stop=new JButton("Stop"),reload=new JButton("Build and reload"),send=new JButton("Send");
    private List<String> shown=List.of();
    private Servers.Session selected() { return (Servers.Session)instances.getSelectedItem(); }

    private final JButton start=new JButton("Start",AllIcons.Actions.Execute);
    private final JButton debug=new JButton("Debug",AllIcons.Actions.StartDebugger);
    private final JLabel sdkName=new JLabel(),files=new JLabel(),target=new JLabel(),uptime=new JLabel();
    private final JBTextArea hint=new JBTextArea(3,20),log=new JBTextArea();
    private final JCheckBox follow=new JCheckBox("Auto-scroll",true);
    private final Project project;
    private boolean existing;
    private final JComboBox<String> mode=new JComboBox<>(new String[]{"Project server", "HyNexus workspace"});

    private static JPanel section(String title,JComponent... rows) {
        var box=new JPanel(new GridBagLayout());
        var constraints=new GridBagConstraints();
        constraints.gridx=0;
        constraints.weightx=1;
        constraints.fill=GridBagConstraints.HORIZONTAL;
        box.setBorder(BorderFactory.createCompoundBorder(JBUI.Borders.customLine(JBColor.border()),
                JBUI.Borders.empty(10)));
        var heading=new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        box.add(heading,constraints);
        constraints.insets=JBUI.insetsTop(6);
        for (var row:rows) box.add(row,constraints);
        return box;
    }
    private static JPanel line(String title,JComponent component) {
        var row=new JPanel(new BorderLayout(8,0));
        var label=new JLabel(title);
        label.setForeground(com.intellij.util.ui.UIUtil.getContextHelpForeground());
        label.setPreferredSize(JBUI.size(105,24));
        row.add(label,BorderLayout.WEST);
        row.add(component);
        return row;
    }
    private static JPanel buttons(JButton... items) {
        var row=new JPanel(new GridLayout(1,0,4,0));
        for (var item:items) row.add(item);
        return row;
    }
    private RunnerAndConfigurationSettings settings() {
        var manager=RunManager.getInstance(project);
        boolean folder=mode.getSelectedIndex()==0;
        var selected=manager.getSelectedConfiguration();
        if (selected!=null && selected.getConfiguration() instanceof ServerType.Config c && c.projectFolder==folder)
            return selected;
        return manager.getAllSettings().stream().filter(r -> r.getConfiguration() instanceof ServerType.Config c
                && c.projectFolder==folder).findFirst().orElse(null);
    }
    private void launch(boolean edit,boolean debugging) {
        var manager=RunManager.getInstance(project);
        var config=settings();
        boolean fresh=config==null;
        if (fresh) {
            config=manager.createConfiguration(mode.getSelectedIndex()==0?"Hytale (server/)":"Hytale (workspace)",ServerType.class);
            ((ServerType.Config)config.getConfiguration()).projectFolder=mode.getSelectedIndex()==0;
        }
        if ((edit || fresh) && !com.intellij.execution.impl.RunDialog.editConfiguration(project,config,"Hytale server settings")) return;
        if (fresh) manager.addConfiguration(config);
        manager.setSelectedConfiguration(config);
        var c=(ServerType.Config)config.getConfiguration();
        mode.setSelectedIndex(c.projectFolder?0:1);
        inspect();
        if (edit) return;
        if (c.projectFolder && Messages.showYesNoDialog(project,
                "Start the existing server/ on 127.0.0.1:"+c.port+"? This runs installed mods and can change world data. "
                +"Stop other servers using this folder first. No Gradle deployment will run.",
                "Start Project Server",Messages.getQuestionIcon())!=Messages.YES) return;
        ProgramRunnerUtil.executeConfiguration(config,debugging?DefaultDebugExecutor.getDebugExecutorInstance():
                DefaultRunExecutor.getRunExecutorInstance());
    }
    private void inspect() {
        boolean folder=mode.getSelectedIndex()==0;
        var sdk=ProjectRootManager.getInstance(project).getProjectSdk();
        sdkName.setText(sdk==null?"Select JDK 25 in Project Structure":sdk.getName());
        var config=settings();
        int port=config==null?5520:((ServerType.Config)config.getConfiguration()).port;
        files.setText(folder?(existing?"server/  \u00b7  JAR and assets found":"Missing JAR or Assets.zip"):"Gradle  \u00b7  deployHytale required");
        target.setText("127.0.0.1:"+port+(folder?"  \u00b7  Authenticated":"  \u00b7  Offline"));
        hint.setText(folder?(existing?"Start runs the installed mods in server/mods. To update a mod, stop the server and run your project's deployment task first.":"Place HytaleServer.jar and Assets.zip in the project's server/ folder, then refresh."):
                "Start builds and deploys to .hynexus/servers. Use this mode for projects using the HyNexus Gradle plugin.");
        start.setEnabled(sdk!=null && (!folder || existing));
        debug.setEnabled(start.isEnabled());
        manage.setVisible(!folder);
        manage.getParent().revalidate();
        manage.getParent().repaint();
    }
    private void discover(boolean initial) {
        if (project.getBasePath()==null) return;
        Path root=Path.of(project.getBasePath());
        var app=com.intellij.openapi.application.ApplicationManager.getApplication();
        app.executeOnPooledThread(() -> {
            boolean found=ServerType.Config.hasServer(root);
            app.invokeLater(() -> {
                if (project.isDisposed()) return;
                existing=found;
                if (initial) mode.setSelectedIndex(found?0:1);
                inspect();
            });
        });
    }

    ServerPanel(Project project,ToolWindow window) {
        this.project=project;
        service=project.getService(Servers.class);
        JPanel panel=new JPanel(new BorderLayout());
        var stack=new JPanel();
        stack.setLayout(new BoxLayout(stack,BoxLayout.Y_AXIS));
        stack.setBorder(JBUI.Borders.empty(10));
        var settings=new JButton("Settings",AllIcons.General.Settings);
        var refresh=new JButton("Refresh",AllIcons.Actions.Refresh);
        start.addActionListener(e -> launch(false,false));
        debug.addActionListener(e -> launch(false,true));
        settings.addActionListener(e -> launch(true,false));
        refresh.addActionListener(e -> { discover(false); refresh(true); });
        mode.addActionListener(e -> inspect());
        for (var area:new JBTextArea[]{hint,result}) {
            area.setFont(phase.getFont());
            area.setEditable(false);
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            area.setOpaque(false);
        }
        hint.setForeground(com.intellij.util.ui.UIUtil.getContextHelpForeground());
        reload.setToolTipText("Requires a HyNexus workspace with stageHytaleReload");
        stop.setIcon(AllIcons.Actions.Suspend);
        var controls=new JPanel(new BorderLayout(0,8));
        controls.add(section("Server controls",buttons(start,debug,stop),buttons(settings,refresh,manage)));
        controls.add(hint,BorderLayout.SOUTH);
        for (var group:new JComponent[]{
                section("Launch settings",line("Location",mode),line("Project SDK",sdkName),line("Server files",files),line("Connection",target)),
                controls,
                section("Server activity",instances,line("Status",phase),line("Uptime",uptime),line("Bridge",connection),buttons(reload,check)),
                result,maintenance}) {
            group.setAlignmentX(Component.LEFT_ALIGNMENT);
            group.setMaximumSize(new Dimension(Integer.MAX_VALUE,group.getPreferredSize().height));
            stack.add(group);
            stack.add(Box.createVerticalStrut(JBUI.scale(10)));
        }
        panel.add(stack,BorderLayout.NORTH);
        var scroll=new JBScrollPane(panel);
        scroll.setBorder(null);
        inspect();
        discover(true);
        maintenance.putClientProperty("html.disable", Boolean.TRUE);
        manage.addActionListener(e -> manage(project));
        check.addActionListener(e -> {
            var s=selected();
            if (s!=null && s.live()) s.send("update check");
        });
        var console=new JPanel(new BorderLayout(6,6));
        console.setBorder(JBUI.Borders.empty(10));
        log.setEditable(false);
        log.setLineWrap(true);
        log.setBorder(JBUI.Borders.empty(6));
        log.setFont(new Font(Font.MONOSPACED,Font.PLAIN,query.getFont().getSize()));
        var clear=new JButton("Clear");
        var copy=new JButton("Copy all");
        clear.addActionListener(e -> { if (selected()!=null) selected().clear(); log.setText(""); });
        copy.addActionListener(e -> { log.selectAll(); log.copy(); log.select(0,0); });
        var tools=new JPanel(new BorderLayout());
        tools.add(buttons(clear,copy),BorderLayout.WEST);
        tools.add(follow,BorderLayout.EAST);
        console.add(tools,BorderLayout.NORTH);
        console.add(new JBScrollPane(log));
        query.getEmptyText().setText("Enter a command or type a prefix and press Tab");
        var entry=new JPanel(new BorderLayout(4,4));
        entry.add(query);
        entry.add(send,BorderLayout.EAST);

        matches.setVisibleRowCount(4);
        completions.setVisible(false);
        entry.add(completions,BorderLayout.NORTH);
        console.add(entry,BorderLayout.SOUTH);
        maintenance.setText("Open Console for logs and commands.");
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
                    "Send the entered command to "+s.name()+"\u2014","HyNexus Server Command",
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
        Content content=ContentFactory.getInstance().createContent(scroll,"Servers",false);
        Timer timer=new Timer(2000,e -> { if (panel.isShowing() || console.isShowing()) refresh(true); });
        content.setDisposer(timer::stop);
        window.getContentManager().addContent(content);
        window.getContentManager().addContent(ContentFactory.getInstance().createContent(console,"Console",false));
        refresh(true);
        timer.start();
    }

    private void manage(Project project) {
        if (project.getBasePath()==null) return;
        var selected=selected();
        String instance=Messages.showInputDialog(project,"Development instance name","Manage Hytale Files",null,
                selected==null || selected.model==null?"local":selected.name(),null);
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
        completions.setVisible(!items.isEmpty() && !query.getText().isBlank());
        if (!shown.equals(items)) { shown=items;matches.setListData(items.toArray(String[]::new)); }
    }

    private void refresh(boolean poll) {
        if (poll) {
            var all=service.all();
            var previous=selected();
            if (instances.getItemCount()!=all.size() || all.stream().anyMatch(s ->
                    ((DefaultComboBoxModel<?>)instances.getModel()).getIndexOf(s)<0)) {
                instances.setModel(new DefaultComboBoxModel<>(all.toArray(Servers.Session[]::new)));
                if (previous!=null && previous.live()) instances.setSelectedItem(previous);
                else all.stream().filter(item -> !item.finished).findFirst().ifPresent(instances::setSelectedItem);
            }
        }
        var s=selected();
        boolean live=s!=null && s.live();
        if (poll && live) s.poll();
        instances.setVisible(s!=null);
        phase.setText(s==null?"No HyNexus session":s.phase);
        phase.setForeground(live?new JBColor(0x22734A,0x6DC891):com.intellij.util.ui.UIUtil.getLabelForeground());
        connection.setText(s==null?"\u2014":s.bridge+"  \u00b7  "+s.state.commands().size()+" commands");
        long seconds=live?(System.nanoTime()-s.started)/1_000_000_000:0;
        uptime.setText(live?"%02d:%02d:%02d".formatted(seconds/3600,seconds/60%60,seconds%60):"\u2014");
        String text=s==null?"Start a server from the Servers tab to see output here.":s.console();
        if (!text.equals(log.getText())) {
            int caret=log.getCaretPosition();
            log.setText(text);
            log.setCaretPosition(follow.isSelected()?log.getDocument().getLength():Math.min(caret,log.getDocument().getLength()));
        }
        if (poll) {
            boolean folder=mode.getSelectedIndex()==0;
            var config=settings();
            String name=config==null?"local":((ServerType.Config)config.getConfiguration()).instance;
            boolean busy=service.all().stream().anyMatch(item -> !item.finished &&
                    (folder?item.model==null:item.model!=null && name.equalsIgnoreCase(item.name())));
            boolean ready=ProjectRootManager.getInstance(project).getProjectSdk()!=null && (!folder || existing);
            start.setEnabled(!busy && ready);
            debug.setEnabled(!busy && ready);
        }
        stop.setToolTipText(live?"Stop "+s.name():null);
        result.setText(s==null?"":s.result);
        result.setVisible(!result.getText().isBlank());
        stop.setEnabled(live);
        check.setEnabled(live && s.phase.equals("Ready"));
        send.setEnabled(live);
        query.setEnabled(live);
        reload.setEnabled(live && s.model!=null && s.phase.equals("Ready") && s.bridge.equals("Connected") && !s.busy.get());
        suggest();
    }
}
