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
        form=new Form();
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
        final JPanel body=new JPanel(new GridBagLayout());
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
        int index;
        static JSpinner number(int v,int lo,int hi) {
            var spinner=new JSpinner(new SpinnerNumberModel(v,lo,hi,1));
            spinner.setEditor(new JSpinner.NumberEditor(spinner,"#"));
            return spinner;
        }
        Form() {
            body.setBorder(JBUI.Borders.empty(4,12,16,16));
            section("Server paths");
            row("Location",mode);row("Server directory",folder);row("Workspace instance",instance);
            javaPath.getEmptyText().setText("Project SDK or absolute path to bin/java");
            row("Java executable",javaPath);
            section("Mod deployment");
            row("",deploy); row("Gradle archive task",task);
            hint("auto prefers shadowJar, then jar. Example: :mod:jar");
            expected.getEmptyText().setText("Optional Group:Name from manifest.json");
            row("Required mod ID",expected);row("",backupMod);
            hint("Workspaces always run deployHytale.");
            section("Memory and network");
            row("Initial heap (GB)",min);row("Maximum heap (GB)",max);
            hint("0 uses the JVM default. Servers listen on 127.0.0.1 only.");
            row("UDP port",port);row("Authentication",auth);row("",op);row("",early);
            section("Backups");row("",backup);row("Interval (minutes)",frequency);
            section("Advanced");row("JVM arguments",vm);row("Server arguments",args);
            section("Console");row("Maximum lines",lines);row("",follow);row("",timestamps);
            mode.addActionListener(e -> update());
            deploy.addActionListener(e -> update());
            backup.addActionListener(e -> update());
        }
        void update() {
            boolean project=mode.getSelectedIndex()==0;
            folder.setEnabled(project);instance.setEnabled(!project);deploy.setEnabled(project);
            for (var field:new JComponent[]{task,expected,backupMod}) field.setEnabled(project && deploy.isSelected());
            frequency.setEnabled(backup.isSelected());
        }
        GridBagConstraints cell(int x) {
            var g=new GridBagConstraints();
            g.gridx=x;g.gridy=index;g.weightx=x;g.fill=GridBagConstraints.HORIZONTAL;
            g.insets=JBUI.insets(3,0,3,10);
            return g;
        }
        void section(String title) {
            var g=cell(0);g.gridwidth=2;g.insets=JBUI.insets(14,0,5,0);
            body.add(new com.intellij.ui.TitledSeparator(title),g);index++;
        }
        void row(String title,JComponent field) {
            var label=new JLabel(title);
            label.setLabelFor(field);
            body.add(label,cell(0));body.add(field,cell(1));index++;
        }
        void hint(String text) {
            var label=new JBLabel(text);
            label.setForeground(com.intellij.util.ui.UIUtil.getContextHelpForeground());
            row("",label);
        }
        JComponent scroll() {
            var wrap=new JPanel(new BorderLayout());
            wrap.add(body,BorderLayout.NORTH);
            var scroll=new JBScrollPane(wrap);
            scroll.setPreferredSize(JBUI.size(510,430));
            scroll.setBorder(null);
            return scroll;
        }
        String snapshot() {
            var values=new java.util.ArrayList<Object>();
            for (Component c:body.getComponents()) {
                if (c instanceof JTextField t) values.add(t.getText());
                if (c instanceof JCheckBox b) values.add(b.isSelected());
                if (c instanceof JSpinner n) values.add(n.getValue());
                if (c instanceof JComboBox<?> m) values.add(m.getSelectedIndex());
            }
            return values.toString();
        }
        void reset(ServerType.Config c) {
            var o=c.options;
            mode.setSelectedIndex(c.projectFolder?0:1);instance.setText(c.instance);folder.setText(o.folder);
            javaPath.setText(o.javaPath);min.setValue(o.min);max.setValue(c.heap);port.setValue(c.port);
            auth.setSelectedIndex(o.auth.equals("default")?0:o.auth.equals("authenticated")?1:2);
            deploy.setSelected(o.deploy);task.setText(o.task);expected.setText(o.expected);backupMod.setSelected(o.backupMod);
            op.setSelected(o.op);early.setSelected(o.early);backup.setSelected(o.backup);frequency.setValue(o.frequency);
            vm.setText(o.vm);args.setText(o.args);lines.setValue(o.lines);follow.setSelected(o.follow);timestamps.setSelected(o.timestamps);
            update();
        }
        void apply(ServerType.Config c) throws ConfigurationException {
            try {
                for (var spinner:new JSpinner[]{min,max,port,frequency,lines}) spinner.commitEdit();
            } catch (java.text.ParseException e) { throw new ConfigurationException("Check numeric settings"); }
            var o=new Options();
            o.min=(int)min.getValue();
            if ((int)max.getValue()!=0 && o.min>(int)max.getValue()) throw new ConfigurationException("Initial heap exceeds maximum");
            if (!instance.getText().matches("[a-zA-Z][a-zA-Z0-9_-]{0,39}")) throw new ConfigurationException("Invalid workspace name");
            o.folder=folder.getText().strip();o.javaPath=javaPath.getText().strip();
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
