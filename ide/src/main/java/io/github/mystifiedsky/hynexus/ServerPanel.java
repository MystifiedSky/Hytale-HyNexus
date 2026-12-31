package io.github.mystifiedsky.hynexus;

import com.intellij.openapi.project.Project;
import com.intellij.execution.*;
import com.intellij.execution.executors.*;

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
    private JdkFinder detected;
    private String inspectedJava;
    private boolean scanning;
    private int scanId;
    private void detectJava(String path) {
        if (path.equals(inspectedJava)) return;
        inspectedJava=path;
        scanning=true;
        detected=null;
        int id=++scanId;
        var app=com.intellij.openapi.application.ApplicationManager.getApplication();
        app.executeOnPooledThread(() -> {
            if (project.isDisposed()) return;
            var jdk=ServerJava.resolve(project,path);
            app.invokeLater(() -> {
                if (project.isDisposed() || id!=scanId) return;
                detected=jdk;
                scanning=false;
                refresh(true);
            });
        });
    }
    private Servers.Session displayed;
    private String inspectedFolder="";
    private final JLabel memory=new JLabel(),deployment=new JLabel();
    private final JComboBox<String> authentication=new JComboBox<>(new String[]{"Authenticated","Offline"});
    private boolean updating;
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
        label.setPreferredSize(JBUI.size(94,24));
        row.add(label,BorderLayout.WEST);
        component.setMinimumSize(new Dimension(0,component.getPreferredSize().height));
        row.add(component);
        return row;
    }
    private static JPanel buttons(JButton... items) {
        var row=new JPanel(new GridLayout(1,0,4,0)) {
            @Override public void doLayout() {
                int visible=0;
                for (var c:getComponents()) if (c.isVisible()) visible++;
                if (visible==0) return;
                int gap=JBUI.scale(4);
                int width=(getWidth()+gap)/visible-gap;
                int x=0;
                for (var c:getComponents()) if (c.isVisible()) {
                    c.setBounds(x,0,width,getHeight());
                    x+=width+gap;
                }
            }
        };
        row.setMinimumSize(JBUI.size(0,28));
        for (var item:items) {
            item.setMargin(JBUI.insets(2,5));
            row.add(item);
        }
        return row;
    }
    private RunnerAndConfigurationSettings settings() {
        return ServerSettings.find(project,mode.getSelectedIndex()==0);
    }
    private void launch(boolean edit,boolean debugging) {
        var manager=RunManager.getInstance(project);
        var config=settings();
        boolean fresh=config==null;
        if (fresh) {
            config=ServerSettings.create(project,mode.getSelectedIndex()==0);
            manager.addConfiguration(config);
        }
        manager.setSelectedConfiguration(config);
        if (edit) {
            com.intellij.openapi.options.ShowSettingsUtil.getInstance().showSettingsDialog(project,ServerSettings.class);
            inspectedJava=null;
            mode.setSelectedIndex(((ServerType.Config)config.getConfiguration()).projectFolder?0:1);
            discover(false);
            return;
        }
        // Swing button callbacks can run without the write intent needed to save documents.
        var selectedConfig=config;
        com.intellij.openapi.application.ApplicationManager.getApplication().invokeLater(() -> {
            if (project.isDisposed()) return;
            com.intellij.openapi.fileEditor.FileDocumentManager.getInstance().saveAllDocuments();
            ProgramRunnerUtil.executeConfiguration(selectedConfig,debugging?DefaultDebugExecutor.getDebugExecutorInstance():
                    DefaultRunExecutor.getRunExecutorInstance());
        });
    }
    private void inspect() {
        boolean folder=mode.getSelectedIndex()==0;

        var settings=settings();
        var config=settings==null?null:(ServerType.Config)settings.getConfiguration();
        var o=config==null?new ServerSettings.Options():config.options;
        int port=config==null?5520:config.port;
        int heap=config==null?0:config.heap;
        detectJava(o.javaPath);
        sdkName.setText(scanning?"Detecting...":detected==null?"Choose JDK 25+":detected.version()+" ("+detected.source()+")");
        sdkName.setToolTipText(detected==null?"Open Settings to select a JDK":detected.executable().toString());
        files.setText(folder?(existing?o.folder+"/  -  Ready":"Missing JAR or Assets.zip"):"Gradle workspace");
        target.setText("127.0.0.1:"+port+" (UDP)");
        memory.setText(o.min==0 && heap==0?"JVM default":(o.min==0?"Auto":o.min+" GB")+" to "+(heap==0?"auto":heap+" GB"));
        deployment.setText(!folder?"deployHytale":o.deploy?"Build and install ("+o.task+")":"Installed mods only");
        updating=true;
        authentication.setSelectedIndex(o.auth(folder).equals("authenticated")?0:1);
        updating=false;
        hint.setText(!folder?"Builds and deploys to .hynexus/servers with deployHytale.":
                !existing?"Choose the folder containing HytaleServer.jar and Assets.zip in Settings.":
                o.deploy?"Start and Debug rebuild your mod and update its matching JAR in "+o.folder+"/mods.":
                "Automatic deployment is off. Launch uses the currently installed mods.");
        start.setEnabled(detected!=null && (!folder || existing));
        debug.setEnabled(start.isEnabled());
        manage.setVisible(!folder);
        manage.getParent().revalidate();
        manage.getParent().repaint();
    }
    private void discover(boolean initial) {
        if (project.getBasePath()==null) return;
        Path root=Path.of(project.getBasePath());
        var saved=ServerSettings.find(project,true);
        String folder=saved==null?"server":((ServerType.Config)saved.getConfiguration()).options.folder;
        inspectedFolder=folder;
        var app=com.intellij.openapi.application.ApplicationManager.getApplication();
        app.executeOnPooledThread(() -> {
            boolean found=ServerType.Config.hasServer(root.resolve(folder));
            app.invokeLater(() -> {
                if (project.isDisposed() || !inspectedFolder.equals(folder)) return;
                existing=found;
                if (initial) mode.setSelectedIndex(found || saved!=null?0:1);
                inspect();
            });
        });
    }

    ServerPanel(Project project,ToolWindow window) {
        this.project=project;
        service=project.getService(Servers.class);
        JPanel panel=new JPanel(new BorderLayout()) {
            @Override public Dimension getPreferredSize() {
                Dimension size=super.getPreferredSize();
                if (getParent() instanceof JViewport viewport && viewport.getWidth()>0)
                    size.width=viewport.getWidth();
                return size;
            }
        };
        var stack=new JPanel();
        stack.setLayout(new BoxLayout(stack,BoxLayout.Y_AXIS));
        stack.setBorder(JBUI.Borders.empty(10));
        var settings=new JButton("Settings",AllIcons.General.Settings);
        var refresh=new JButton("Refresh",AllIcons.Actions.Refresh);
        start.addActionListener(e -> launch(false,false));
        debug.addActionListener(e -> launch(false,true));
        settings.addActionListener(e -> launch(true,false));
        refresh.addActionListener(e -> { inspectedJava=null; discover(false); refresh(true); });
        mode.addActionListener(e -> { inspect();discover(false); });
        authentication.addActionListener(e -> {
            if (updating) return;
            var manager=RunManager.getInstance(project);
            var config=settings();
            if (config==null) {
                config=ServerSettings.create(project,mode.getSelectedIndex()==0);
                manager.addConfiguration(config);
            }
            ((ServerType.Config)config.getConfiguration()).options.auth=authentication.getSelectedIndex()==0?"authenticated":"offline";
        });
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
                controls,
                section("Launch settings",line("Location",mode),line("Java",sdkName),line("Server files",files),line("Mod",deployment)),
                section("Quick settings",line("Authentication",authentication),line("Heap",memory),line("Connection",target)),
                section("Server activity",instances,line("Status",phase),line("Uptime",uptime),line("Bridge",connection),buttons(reload,check)),
                result,maintenance}) {
            group.setAlignmentX(Component.LEFT_ALIGNMENT);
            group.setMinimumSize(new Dimension(0,group.getPreferredSize().height));
            stack.add(group);
            stack.add(Box.createVerticalStrut(JBUI.scale(10)));
        }
        panel.add(stack,BorderLayout.NORTH);
        var scroll=new JBScrollPane(panel);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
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
        if (displayed!=s) {
            displayed=s;
            if (s!=null) follow.setSelected(s.options.follow);
        }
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
            inspect();
            if (folder && config!=null && !inspectedFolder.equals(((ServerType.Config)config.getConfiguration()).options.folder)) discover(false);
            if (busy) { start.setEnabled(false);debug.setEnabled(false); }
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
