package io.github.mystifiedsky.hynexus;

import com.intellij.execution.*;
import com.intellij.openapi.options.*;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.*;
import com.intellij.util.ui.JBUI;
import java.awt.*;
import javax.swing.*;
import java.nio.file.Path;

public final class ServerSettings implements Configurable {
    private final Project project;
    private Form form;
    private RunnerAndConfigurationSettings settings;
    private String baseline;
    private final JCheckBox ui=new JCheckBox("Highlight and complete .ui files (reopen files)");
    private static final String UI_KEY="hynexus.ui.enabled";

    public ServerSettings(Project project) { this.project=project; }
    static boolean uiEnabled(Project p) {
        return p==null || com.intellij.ide.util.PropertiesComponent.getInstance(p).getBoolean(UI_KEY,true);
    }
    static RunnerAndConfigurationSettings find(Project project,boolean folder) {
        var manager=RunManager.getInstance(project);
        var current=manager.getSelectedConfiguration();
        if (current!=null && current.getConfiguration() instanceof ServerType.Config c && c.projectFolder==folder) return current;
        return manager.getAllSettings().stream().filter(r -> r.getConfiguration() instanceof ServerType.Config c
                && c.projectFolder==folder).findFirst().orElse(null);
    }
    static RunnerAndConfigurationSettings create(Project project,boolean folder) {
        var config=RunManager.getInstance(project).createConfiguration(folder?"HyNexus Server":"HyNexus Workspace",ServerType.class);
        ((ServerType.Config)config.getConfiguration()).projectFolder=folder;
        return config;
    }
    @Override public String getDisplayName() { return "HyNexus Server"; }
    @Override public JComponent createComponent() {
        form=new Form(project);
        form.section("Editor");
        form.row("",ui);
        return form.scroll();
    }
    @Override public void reset() {
        var manager=RunManager.getInstance(project);
        settings=manager.getSelectedConfiguration();
        if (settings==null || !(settings.getConfiguration() instanceof ServerType.Config)) settings=find(project,true);
        if (settings==null) settings=find(project,false);
        if (settings==null) settings=create(project,true);
        form.reset((ServerType.Config)settings.getConfiguration());
        ui.setSelected(uiEnabled(project));
        baseline=form.snapshot();
    }
    @Override public boolean isModified() {
        return form!=null && (!form.snapshot().equals(baseline) || ui.isSelected()!=uiEnabled(project));
    }
    @Override public void apply() throws ConfigurationException {
        form.apply((ServerType.Config)settings.getConfiguration());
        var manager=RunManager.getInstance(project);
        if (!manager.getAllSettings().contains(settings)) manager.addConfiguration(settings);
        manager.setSelectedConfiguration(settings);
        com.intellij.ide.util.PropertiesComponent.getInstance(project).setValue(UI_KEY,ui.isSelected(),true);
        baseline=form.snapshot();
    }
    @Override public void disposeUIResources() { form=null;settings=null; }

    public static final class Options {
        public String folder="server",javaPath="",auth="default",task="auto",expected="",vm="",args="";
        public boolean deploy=true,backupMod=true,op,early,backup,follow=true,timestamps=true;
        public int min,frequency=30,lines=5000;
        String auth(boolean project) { return auth.equals("default")?(project?"authenticated":"offline"):auth; }
    }
    static final class Form {
        JPanel body;
        final JComboBox<String> mode=new JComboBox<>(new String[]{"Project server","HyNexus workspace"});
        final JComboBox<String> auth=new JComboBox<>(new String[]{"Default for server location","Authenticated","Offline"});
        final JBTextField folder=new JBTextField(),javaPath=new JBTextField(),instance=new JBTextField(),
                task=new JBTextField(),expected=new JBTextField(),vm=new JBTextField(),args=new JBTextField();
        final JSpinner port=number(5520,1024,65535),min=number(0,0,256),max=number(0,0,256),
                frequency=number(30,1,1440),lines=number(5000,100,100000);
        final JCheckBox deploy=new JCheckBox("Build and install before Run and Debug"),
                backupMod=new JCheckBox("Keep a backup of the previous mod JAR"),
                op=new JCheckBox("Allow operator commands"),early=new JCheckBox("Accept early plugins"),
                backup=new JCheckBox("Enable automatic world backups"),
                follow=new JCheckBox("Auto-scroll to the latest output"),timestamps=new JCheckBox("Show timestamps");
        final Project project;
        final JTabbedPane tabs=new JTabbedPane();
        final JLabel javaStatus=note("Checking Java..."),serverStatus=note("Checking server files...");
        final JLabel address=note(""),authHelp=note("");
        final JButton auto=new JButton("Auto"),browse=new JButton("Browse...");
        final java.util.List<Component> projectRows=new java.util.ArrayList<>(),workspaceRows=new java.util.ArrayList<>();
        final java.util.List<Component> deployRows=new java.util.ArrayList<>();
        final Timer delay=new Timer(280,e -> validatePaths());
        boolean filling;
        String automatic="";
        int revision;
        int index;

        static JSpinner number(int v,int lo,int hi) {
            var spinner=new JSpinner(new SpinnerNumberModel(v,lo,hi,1));
            spinner.setEditor(new JSpinner.NumberEditor(spinner,"#"));
            spinner.setPreferredSize(JBUI.size(100,28));
            return spinner;
        }
        static JLabel note(String text) {
            var label=new JBLabel(text);
            label.setForeground(com.intellij.util.ui.UIUtil.getContextHelpForeground());
            label.setFont(com.intellij.util.ui.UIUtil.getLabelFont(com.intellij.util.ui.UIUtil.FontSize.SMALL));
            return label;
        }
        static JPanel inline(JComponent... fields) {
            var box=new JPanel(new FlowLayout(FlowLayout.LEADING,0,0));
            for (var field:fields) {
                if (box.getComponentCount()>0) box.add(Box.createHorizontalStrut(JBUI.scale(8)));
                box.add(field);
            }
            return box;
        }
        static JPanel withActions(JComponent field,JComponent... buttons) {
            var box=new JPanel(new BorderLayout(JBUI.scale(5),0));
            box.add(field);
            box.add(inline(buttons),BorderLayout.EAST);
            return box;
        }
        void tab(String title) {
            body=new JPanel(new GridBagLayout());
            body.setBorder(JBUI.Borders.empty(0,8,18,14));
            var wrap=new JPanel(new BorderLayout());
            wrap.add(body,BorderLayout.NORTH);
            var scroll=new JBScrollPane(wrap);
            scroll.setBorder(null);
            scroll.getVerticalScrollBar().setUnitIncrement(JBUI.scale(14));
            tabs.addTab(title,scroll);
            index=0;
        }
        Form(Project project) {
            this.project=project;
            delay.setRepeats(false);
            tab("Server");
            section("Environment");
            row("Location",inline(mode));
            var choose=new JButton("Browse...");
            choose.addActionListener(e -> chooseFile(true));
            group(projectRows,() -> {
                row("Server directory",withActions(folder,choose));
                row("",serverStatus);
            });
            group(workspaceRows,() -> {
                row("Workspace",instance);
                hint("Named instances live under .hynexus/servers.");
            });
            javaPath.getEmptyText().setText("Detect a JDK or select bin/java");
            row("Java executable",withActions(javaPath,browse,auto));
            row("",javaStatus);
            auto.setToolTipText("Clear the manual override and detect Java again");
            auto.addActionListener(e -> { automatic=""; javaPath.setText(""); validatePaths(); });
            browse.addActionListener(e -> chooseFile(false));
            section("Memory");
            row("Initial heap",inline(min,note("GB   /   -Xms")));
            row("Maximum heap",inline(max,note("GB   /   -Xmx")));
            hint("Use 0 to let Java choose the heap size.");
            section("Network and permissions");
            port.addChangeListener(e -> updateAddress());
            var copy=new JButton("Copy address");
            copy.addActionListener(e -> {
                com.intellij.openapi.ide.CopyPasteManager.getInstance().setContents(
                    new java.awt.datatransfer.StringSelection("127.0.0.1:"+port.getValue()));
                copy.setText("Copied");
                Timer reset=new Timer(1300,x -> copy.setText("Copy address"));
                reset.setRepeats(false);
                reset.start();
            });
            row("UDP port",inline(port,address,copy));
            row("Authentication",inline(auth));
            row("",authHelp);
            row("",op);row("",early);
            hint("Only enable early plugins from sources you trust.");
            tab("Deployment");
            section("Mod installation");
            group(workspaceRows,() -> hint("HyNexus workspaces build and install with deployHytale."));
            group(projectRows,() -> {
                row("",deploy);
                hint("A failed build stops the launch and keeps the installed mod.");
                group(deployRows,() -> {
                    row("Archive task",task);
                    hint("Auto prefers shadowJar, then jar. For a module, use :mod:jar.");
                    expected.getEmptyText().setText("Optional Group:Name from manifest.json");
                    row("Required mod ID",expected);
                    hint("Only install an archive whose manifest matches this ID.");
                    row("",backupMod);
                    hint("One previous copy is kept in .hynexus-mod-backups.");
                });
            });
            section("World backups");
            row("",backup);
            row("Backup interval",inline(frequency,note("minutes")));
            tab("Advanced");
            section("Launch arguments");
            vm.getEmptyText().setText("Optional JVM flags");
            args.getEmptyText().setText("Optional Hytale server flags");
            row("JVM arguments",vm);
            hint("Passed to Java before the server JAR.");
            row("Server arguments",args);
            hint("Configure the port and authentication on the Server tab.");
            section("Console");
            row("History",inline(lines,note("lines")));
            row("",follow);row("",timestamps);
            mode.addActionListener(e -> update());
            deploy.addActionListener(e -> update());
            backup.addActionListener(e -> update());
            auth.addActionListener(e -> update());
            var listener=new com.intellij.ui.DocumentAdapter() {
                @Override protected void textChanged(javax.swing.event.DocumentEvent event) {
                    if (filling) return;
                    revision++;
                    delay.restart();
                }
            };
            javaPath.getDocument().addDocumentListener(listener);
            folder.getDocument().addDocumentListener(listener);
        }
        void chooseFile(boolean directory) {
            var descriptor=directory?com.intellij.openapi.fileChooser.FileChooserDescriptorFactory.createSingleFolderDescriptor():
                    com.intellij.openapi.fileChooser.FileChooserDescriptorFactory.createSingleFileDescriptor();
            var root=project.getBasePath()==null?null:Path.of(project.getBasePath());
            var start=directory && root!=null?com.intellij.openapi.vfs.LocalFileSystem.getInstance().findFileByNioFile(root):null;
            var file=com.intellij.openapi.fileChooser.FileChooser.chooseFile(descriptor,project,start);
            if (file==null) return;
            Path path=file.toNioPath();
            if (!directory) { javaPath.setText(path.toString());return; }
            if (root==null || !path.startsWith(root) || path.equals(root)) {
                com.intellij.openapi.ui.Messages.showErrorDialog(project,"Choose a directory inside this project.","Server Directory");
                return;
            }
            folder.setText(root.relativize(path).toString());
        }
        String manual() {
            String text=javaPath.getText().strip();
            return text.equals(automatic)?"":text;
        }
        void validatePaths() {
            delay.stop();
            int id=++revision;
            String override=manual(),dir=folder.getText().strip(),root=project.getBasePath();
            javaStatus.setText("Checking Java...");
            var app=com.intellij.openapi.application.ApplicationManager.getApplication();
            app.executeOnPooledThread(() -> {
                if (project.isDisposed()) return;
                var match=ServerJava.resolve(project,override);
                boolean ready=false;
                try { if (root!=null) ready=ServerType.Config.hasServer(ModInstaller.directory(Path.of(root),dir)); }
                catch (java.io.IOException | IllegalArgumentException ignored) { }
                boolean found=ready;
                SwingUtilities.invokeLater(() -> {
                    if (project.isDisposed() || id!=revision) return;
                    if (override.isEmpty()) {
                        filling=true;
                        automatic=match==null?"":match.executable().toString();
                        if (!automatic.equals(javaPath.getText())) javaPath.setText(automatic);
                        javaPath.setToolTipText(automatic);
                        filling=false;
                    }
                    setStatus(javaStatus,match!=null,match==null?"Select a full JDK 25 or newer.":
                            "Java "+match.version()+"  /  "+match.source());
                    setStatus(serverStatus,found,found?"HytaleServer.jar and Assets.zip found":
                            "Choose a project folder with HytaleServer.jar and Assets.zip.");
                    auto.setEnabled(!override.isEmpty() || match==null);
                });
            });
        }
        void setStatus(JLabel label,boolean ok,String message) {
            label.setText(message);
            label.setIcon(ok?com.intellij.icons.AllIcons.General.InspectionsOK:com.intellij.icons.AllIcons.General.Warning);
        }
        void updateAddress() { address.setText("127.0.0.1:"+port.getValue()); }
        void group(java.util.List<Component> rows,Runnable add) {
            int first=body.getComponentCount();
            add.run();
            for (int i=first;i<body.getComponentCount();i++) rows.add(body.getComponent(i));
        }
        void update() {
            boolean folderMode=mode.getSelectedIndex()==0;
            projectRows.forEach(c -> c.setVisible(folderMode));
            workspaceRows.forEach(c -> c.setVisible(!folderMode));
            deployRows.forEach(c -> c.setVisible(folderMode && deploy.isSelected()));
            frequency.setEnabled(backup.isSelected());
            boolean online=auth.getSelectedIndex()==1 || (auth.getSelectedIndex()==0 && folderMode);
            authHelp.setText(online?"Authenticated connections require a Hytale account.":"Offline access is for local testing only.");
            updateAddress();
            tabs.revalidate();
            tabs.repaint();
        }
        GridBagConstraints cell(int x) {
            var g=new GridBagConstraints();
            g.gridx=x;g.gridy=index;g.weightx=x;g.fill=GridBagConstraints.HORIZONTAL;
            g.insets=JBUI.insets(4,0,4,10);
            return g;
        }
        void section(String title) {
            var g=cell(0);g.gridwidth=2;g.insets=JBUI.insets(index==0?12:20,0,8,0);
            body.add(new com.intellij.ui.TitledSeparator(title),g);index++;
        }
        void row(String title,JComponent field) {
            var label=new JLabel(title.isEmpty()?"":title+":");
            label.setLabelFor(field);
            var left=cell(0);
            left.insets=JBUI.insets(3,16,3,12);
            body.add(label,left);
            var right=cell(1);
            if (field instanceof JLabel) right.insets=JBUI.insets(0,3,5,0);
            body.add(field,right);
            index++;
        }
        void hint(String text) { row("",note(text)); }
        JComponent scroll() {
            tabs.setPreferredSize(JBUI.size(510,430));
            return tabs;
        }
        String snapshot() {
            return java.util.List.of(mode.getSelectedIndex(),folder.getText(),instance.getText(),manual(),
                    min.getValue(),max.getValue(),port.getValue(),auth.getSelectedIndex(),op.isSelected(),early.isSelected(),
                    deploy.isSelected(),task.getText(),expected.getText(),backupMod.isSelected(),backup.isSelected(),
                    frequency.getValue(),vm.getText(),args.getText(),lines.getValue(),follow.isSelected(),timestamps.isSelected()).toString();
        }
        void reset(ServerType.Config c) {
            var o=c.options;
            mode.setSelectedIndex(c.projectFolder?0:1);instance.setText(c.instance);folder.setText(o.folder);
            automatic="";
            javaPath.setText(o.javaPath);min.setValue(o.min);max.setValue(c.heap);port.setValue(c.port);
            auth.setSelectedIndex(o.auth.equals("default")?0:o.auth.equals("authenticated")?1:2);
            deploy.setSelected(o.deploy);task.setText(o.task);expected.setText(o.expected);backupMod.setSelected(o.backupMod);
            op.setSelected(o.op);early.setSelected(o.early);backup.setSelected(o.backup);frequency.setValue(o.frequency);
            vm.setText(o.vm);args.setText(o.args);lines.setValue(o.lines);follow.setSelected(o.follow);timestamps.setSelected(o.timestamps);
            update();
            validatePaths();
        }
        void apply(ServerType.Config c) throws ConfigurationException {
            try {
                for (var spinner:new JSpinner[]{min,max,port,frequency,lines}) spinner.commitEdit();
            } catch (java.text.ParseException e) { throw new ConfigurationException("Check numeric settings"); }
            var o=new Options();
            o.min=(int)min.getValue();
            if ((int)max.getValue()!=0 && o.min>(int)max.getValue()) throw new ConfigurationException("Initial heap exceeds maximum");
            if (!instance.getText().matches("[a-zA-Z][a-zA-Z0-9_-]{0,39}")) throw new ConfigurationException("Invalid workspace name");
            o.folder=folder.getText().strip();o.javaPath=manual();
            try {
                if (o.folder.isBlank() || Path.of(o.folder).isAbsolute() || Path.of(o.folder).normalize().startsWith(".."))
                    throw new ConfigurationException("Use a project-relative server directory");
                if (!o.javaPath.isEmpty() && !Path.of(o.javaPath).isAbsolute()) throw new ConfigurationException("Use an absolute Java path");
            } catch (java.nio.file.InvalidPathException ex) { throw new ConfigurationException("Invalid file path"); }
            o.task=task.getText().strip();o.expected=expected.getText().strip();o.deploy=deploy.isSelected();
            if (mode.getSelectedIndex()==0 && o.deploy && !o.task.matches(":?[A-Za-z0-9_.-]+(:[A-Za-z0-9_.-]+)*"))
                throw new ConfigurationException("Choose auto or a Gradle archive task");
            o.auth=new String[]{"default","authenticated","offline"}[auth.getSelectedIndex()];
            o.backupMod=backupMod.isSelected();o.op=op.isSelected();o.early=early.isSelected();
            o.backup=backup.isSelected();o.frequency=(int)frequency.getValue();o.vm=vm.getText();o.args=args.getText();
            o.lines=(int)lines.getValue();o.follow=follow.isSelected();o.timestamps=timestamps.isSelected();
            c.instance=instance.getText();c.port=(int)port.getValue();c.heap=(int)max.getValue();
            c.projectFolder=mode.getSelectedIndex()==0;c.options=o;
        }
    }
}
