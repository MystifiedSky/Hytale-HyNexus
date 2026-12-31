package io.github.mystifiedsky.hynexus;

import com.intellij.openapi.application.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.wm.*;
import com.intellij.ui.components.*;
import com.intellij.ui.content.ContentFactory;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import javax.swing.*;

public final class Toolbox implements ToolWindowFactory {
    @Override public void createToolWindowContent(Project project, ToolWindow window) {
        new ServerPanel(project,window);
        new Explorer(project,window);
        new Designer(project,window);
    }

    static JPanel pane(String title,JComponent component) {
        var panel=new JPanel(new BorderLayout(0,5));
        var header=new JLabel(title);
        header.setFont(header.getFont().deriveFont(Font.BOLD));
        header.setBorder(com.intellij.util.ui.JBUI.Borders.emptyTop(6));
        panel.add(header,BorderLayout.NORTH);
        panel.add(new JBScrollPane(component));
        return panel;
    }

    private static final class Explorer {
        private final Project project;
        private final Application app=ApplicationManager.getApplication();
        private final AtomicLong revision=new AtomicLong();
        private final JComboBox<String> source=new JComboBox<>(new String[]{"Game assets","Server API",
                "Items","NPC roles","Prefabs","UI","Game data","Textures"});
        private final JBTextField query=new JBTextField();
        private final JButton search=new JButton("Search"),create=new JButton("Create plugin in project...");
        private final JBList<String> results=new JBList<>();
        private final JBTextArea details=new JBTextArea();
        private final JLabel status=new JLabel("Discovering game..."),image=new JLabel();
        private final JPanel output=new JPanel(new BorderLayout());
        private final com.intellij.ui.JBSplitter split=new com.intellij.ui.JBSplitter(true,"HyNexus.browser",.5f);
        private Catalog index;
        private Future<?> pending;
        private String category;
        private volatile boolean closed;

        Explorer(Project project,ToolWindow window) {
            this.project=project;
            JPanel panel=new JPanel(new BorderLayout(6,6));
            panel.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
            JPanel controls=new JPanel(new BorderLayout(4,4));
            query.getEmptyText().setText("Path or class name");
            controls.add(source,BorderLayout.NORTH);
            controls.add(query,BorderLayout.CENTER);
            controls.add(search,BorderLayout.EAST);
            controls.add(status,BorderLayout.SOUTH);
            details.setLineWrap(true);
            details.setWrapStyleWord(true);
            details.setEditable(false);
            image.setHorizontalAlignment(SwingConstants.CENTER);
            output.add(image,BorderLayout.NORTH);
            output.add(details,BorderLayout.CENTER);
            results.getEmptyText().setText("Choose a category and search");
            split.setFirstComponent(pane("Results",results));
            split.setSecondComponent(pane("Preview",output));
            details.setFont(new Font(Font.MONOSPACED,Font.PLAIN,query.getFont().getSize()));
            details.setBorder(com.intellij.util.ui.JBUI.Borders.empty(8));
            search.setIcon(com.intellij.icons.AllIcons.Actions.Search);
            create.setIcon(com.intellij.icons.AllIcons.General.Add);
            results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            results.setCellRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean selected,boolean focus) {
                    String path=value.toString();
                    var label=(JLabel)super.getListCellRendererComponent(list,"",i,selected,focus);
                    label.putClientProperty("html.disable",Boolean.TRUE);
                    label.setIcon(path.endsWith(".png")?com.intellij.icons.AllIcons.FileTypes.Image:com.intellij.icons.AllIcons.FileTypes.Text);
                    label.setBorder(com.intellij.util.ui.JBUI.Borders.empty(3,5));
                    label.setText(path.substring(path.lastIndexOf('/')+1));
                    return label;
                }
            });
            status.putClientProperty("html.disable",Boolean.TRUE);
            panel.add(controls,BorderLayout.NORTH);
            panel.add(split,BorderLayout.CENTER);
            panel.add(create,BorderLayout.SOUTH);
            search.addActionListener(e -> search());
            source.addActionListener(e -> { if (source.isEnabled()) search(); });
            query.addActionListener(e -> search());
            results.addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting() && results.getSelectedValue()!=null) preview(results.getSelectedValue());
            });
            create.addActionListener(e -> create());
            var content=ContentFactory.getInstance().createContent(panel,"Explorer",false);
            content.setDisposer(() -> {
                closed=true;
                revision.incrementAndGet();
                if (pending!=null) pending.cancel(true);
            });
            window.getContentManager().addContent(content);
            run(() -> {
                Catalog c=catalog();
                var status=c.status();
                return () -> show("Hytale "+status.get("version"),status.get("apiClasses")+" API classes\n"+
                        status.get("assets")+" game assets\n\nChoose a category, search, then select a result to preview.",null);
            },true);
        }
        private synchronized Catalog catalog() {
            if (index==null) index=new Catalog(Installation.discover());
            return index;
        }
        private void show(String title,String text,Icon icon) {
            status.setText(!search.isEnabled() || results.getModel().getSize()==0?title:(results.getModel().getSize()==100?"First 100":results.getModel().getSize())+" results   \u00b7   "+title);
            details.setText(text);
            details.setCaretPosition(0);
            image.setIcon(icon);
        }
        private void run(Callable<Runnable> work, boolean exclusive) {
            long id=revision.incrementAndGet();
            if (pending!=null) pending.cancel(true);
            show("Working...","",null);
            if (exclusive) {
                results.clearSelection();
                results.setListData(new String[0]);
                search.setEnabled(false);source.setEnabled(false);create.setEnabled(false);
            }
            pending=app.executeOnPooledThread(() -> {
                Runnable result;
                try {result=work.call();}
                catch (Exception e) {result=() -> show("Could not complete request",e.getMessage(),null);}
                Runnable update=result;
                app.invokeLater(() -> {
                    if (closed || project.isDisposed() || id!=revision.get()) return;
                    search.setEnabled(true);source.setEnabled(true);create.setEnabled(project.getBasePath()!=null);
                    update.run();
                });
            });
        }
        private void search() {
            if (!search.isEnabled()) return;
            category=(String)source.getSelectedItem();
            String term=query.getText().strip();
            run(() -> {
                var hits=catalog().search(category,term);
                return () -> {
                    results.setListData(hits.toArray(String[]::new));
                    results.getEmptyText().setText("No matches. Try a shorter name.");
                    if (hits.isEmpty()) show("No results","Try another category or remove part of your search.",null);
                    else results.setSelectedIndex(0);
                };
            },true);
        }
        private void preview(String name) {
            boolean api=category.equals("Server API");
            run(() -> {
                var c=catalog();
                if (api) {
                    String text=String.join("\n\n",c.members(name));
                    return () -> show("JVM signatures",name+"\n\n"+text,null);
                }
                if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".png")) {
                    byte[] data=c.read(false,name,8*1024*1024);
                    try (var stream=ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
                        var reader=ImageIO.getImageReadersByFormatName("PNG").next();
                        try {
                            reader.setInput(stream);
                            int w=reader.getWidth(0),h=reader.getHeight(0);
                            if ((long)w*h>16000000) throw new IOException("Image exceeds 16 megapixels");
                            var pixels=reader.read(0);
                            double scale=Math.min(6,300.0/Math.max(w,h));
                            var scaled=new BufferedImage(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)),BufferedImage.TYPE_INT_ARGB);
                            var g=scaled.createGraphics();
                            g.drawImage(pixels,0,0,scaled.getWidth(),scaled.getHeight(),null);
                            g.dispose();
                            return () -> show(w+" × "+h,name,new ImageIcon(scaled));
                        } finally {reader.dispose();}
                    }
                }
                if (name.endsWith(".prefab.json")) {
                    var data=new Lookups(c).lookup("inspect_prefab",name);
                    return () -> show("Prefab  ·  "+data.get("entries")+" entries",name+"\n\n"+data.get("topLevel"),null);
                }
                try {
                    String text=c.text(name,2*1024*1024);
                    String sample=text.length()>64000?text.substring(0,64000)+"\n… preview truncated":text;
                    return () -> show("Read-only preview",name+"\n\n"+sample,null);
                } catch (IOException e) {
                    return () -> show("Path only",name+"\n\n"+e.getMessage(),null);
                }
            },false);
        }
        private void create() {
            String name=Messages.showInputDialog(project,"New subdirectory and class name","HyNexus",null);
            if (name==null) return;
            String[] choices={"Java","Kotlin"};
            int language=Messages.showDialog(project,"Select the plugin language","HyNexus",choices,0,null);
            if (language<0) return;
            String base=project.getBasePath();
            run(() -> {
                Path dir=Path.of(base).resolve(name);
                Scaffold.create(dir,name,language==1);
                com.intellij.openapi.vfs.LocalFileSystem.getInstance().refreshAndFindFileByNioFile(dir);
                return () -> show("Created "+name,dir+"\n\nOpen this folder as a Gradle project using Java 25. Select Hytale to run or debug.",null);
            },true);
        }
    }
}
