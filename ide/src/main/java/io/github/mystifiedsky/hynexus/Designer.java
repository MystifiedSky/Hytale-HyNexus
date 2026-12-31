package io.github.mystifiedsky.hynexus;

import com.intellij.openapi.application.*;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.*;
import com.intellij.openapi.fileEditor.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.ui.components.*;
import com.intellij.ui.content.ContentFactory;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Future;
import java.util.regex.*;
import javax.swing.*;
import javax.swing.event.*;

/** Project-scoped editor for a snapshot of an open document, guarded by its modification stamp. */
final class Designer {
    private final Project project;
    private final JBTextField search=new JBTextField(), value=new JBTextField();
    private final JBList<AssetDocument.Part> list=new JBList<>();
    private final JLabel status=new JLabel("Select a .ui or JSON document and choose Load.");
    private final JButton apply=new JButton("Apply"), previous=new JButton("Previous"), next=new JButton("Next");
    private final Preview preview=new Preview();
    private final Application app=ApplicationManager.getApplication();
    private Editor editor;
    private AssetDocument model;
    private int first;
    private long stamp,generation;
    private boolean ui;
    private final javax.swing.Timer debounce=new javax.swing.Timer(450,event -> load(first));
    private com.intellij.openapi.Disposable subscription;
    private Document watched;
    private boolean closed;
    private Future<?> parsing;

    Designer(Project project, ToolWindow window) {
        this.project=project;
        debounce.setRepeats(false);
        var panel=new JPanel(new BorderLayout(6,6));
        panel.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        var load=new JButton("Load active file");
        var toolbar=new JPanel(new GridLayout(1,3,3,3));
        toolbar.add(load);toolbar.add(previous);toolbar.add(next);
        var header=new JPanel(new GridLayout(3,1,2,2));
        header.add(toolbar);header.add(status);header.add(search);
        search.getEmptyText().setText("Filter this page by name or value");
        value.getEmptyText().setText("Select a property to edit its value");
        var entry=new JPanel(new BorderLayout(3,3));
        entry.add(value,BorderLayout.CENTER);
        entry.add(apply,BorderLayout.EAST);
        var split=new com.intellij.ui.JBSplitter(true,"HyNexus.designer",.55f);
        split.setFirstComponent(Toolbox.pane("Properties",list));
        split.setSecondComponent(Toolbox.pane("Source preview",preview));
        list.getEmptyText().setText("Open an asset in the editor and click Load active file");
        load.setIcon(com.intellij.icons.AllIcons.Actions.MenuOpen);
        value.setEditable(false);
        panel.add(header,BorderLayout.NORTH);
        panel.add(split,BorderLayout.CENTER);
        panel.add(entry,BorderLayout.SOUTH);
        load.addActionListener(e -> load(0));
        previous.addActionListener(e -> load(Math.max(0,first-AssetDocument.PAGE_SIZE)));
        next.addActionListener(e -> load(first+AssetDocument.PAGE_SIZE));
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void changedUpdate(DocumentEvent e) { filter(); }
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
        });
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            var part=list.getSelectedValue();
            boolean editable=part!=null && part.scalar() && part.end()-part.start()<=8192 && current();
            apply.setEnabled(editable);
            value.setEditable(editable);
            value.setText(editable?model.value(part):"");
            preview.repaint();
            if (part!=null && current()) {
                var target=editor;
                app.invokeLater(() -> {
                    if (project.isDisposed() || editor!=target || !current() || list.getSelectedValue()!=part) return;
                    editor.getCaretModel().moveToOffset(part.start());
                    editor.getScrollingModel().scrollToCaret(ScrollType.CENTER);
                });
            }
        });
        apply.addActionListener(e -> change());
        value.addActionListener(e -> apply.doClick());
        apply.setEnabled(false);
        previous.setEnabled(false);next.setEnabled(false);
        var content=ContentFactory.getInstance().createContent(panel,"Designer",false);
        content.setDisposer(() -> {
            closed=true;
            debounce.stop();
            if (subscription!=null) com.intellij.openapi.util.Disposer.dispose(subscription);
            generation++; if (parsing!=null) parsing.cancel(true); editor=null;model=null; });
        window.getContentManager().addContent(content);
    }
    private boolean current() {
        return editor!=null && !editor.isDisposed() && editor.getDocument().getModificationStamp()==stamp;
    }
    private void load(int page) {
        app.invokeLater(() -> {
            if (closed || project.isDisposed()) return;
            Editor selected=FileEditorManager.getInstance(project).getSelectedTextEditor();
            if (selected==null) { status.setText("Open a .ui, prefab or NPC file first.");return; }
            Document doc=selected.getDocument();
            var file=FileDocumentManager.getInstance().getFile(doc);
            if (file==null || !Set.of("ui","json","blockymodel","blockyanim").contains(Objects.toString(file.getExtension(),""))) {
                status.setText("Choose .ui, JSON, .blockymodel or .blockyanim");return;
            }
            debounce.stop();
            if (watched!=doc) {
                if (subscription!=null) com.intellij.openapi.util.Disposer.dispose(subscription);
                watched=doc;
                subscription=com.intellij.openapi.util.Disposer.newDisposable();
                doc.addDocumentListener(new com.intellij.openapi.editor.event.DocumentListener() {
                    @Override public void documentChanged(com.intellij.openapi.editor.event.DocumentEvent event) {
                        app.invokeLater(() -> {
                            if (closed || project.isDisposed() || watched!=doc || current()) return;
                            apply.setEnabled(false);
                            status.setText("Refreshing changed document...");
                            if (FileEditorManager.getInstance(project).getSelectedTextEditor()==selected)
                                debounce.restart();
                        });
                    }
                },subscription);
            }
            var snapshot=doc.getImmutableCharSequence();
            var revision=doc.getModificationStamp();
            boolean isUi="ui".equals(file.getExtension());
            int start=selected==editor?page:0;
            if (parsing!=null) parsing.cancel(true);
            long id=++generation;
            editor=null;model=null;
            apply.setEnabled(false);previous.setEnabled(false);next.setEnabled(false);
            filter();preview.clear();
            status.setText("Reading "+file.getName());
            parsing=app.executeOnPooledThread(() -> {
                try {
                    String text=snapshot.toString();
                    var parsed=AssetDocument.page(text,isUi,start);
                    app.invokeLater(() -> {
                        if (id!=generation || project.isDisposed()) return;
                        if (start>0 && start>=parsed.count()) {load(0);return;}
                        first=start;editor=selected;stamp=revision;ui=isUi;
                        if (!current()) {status.setText("File changed. Load it again.");return;}
                        model=parsed;
                        previous.setEnabled(first>0);
                        next.setEnabled(first+AssetDocument.PAGE_SIZE<model.count());
                        status.setText(file.getName()+"  ·  "+model.count()+" entries  ·  Page "+(first/AssetDocument.PAGE_SIZE+1));
                        filter();preview.layoutModel();
                    });
                } catch (IllegalArgumentException e) {
                    app.invokeLater(() -> {if (id==generation) status.setText(e.getMessage());});
                }
            });
        });
    }
    private void filter() {
        if (model==null) {list.setListData(new AssetDocument.Part[0]);return;}
        String needle=search.getText().strip().toLowerCase(Locale.ROOT);
        list.setListData(model.parts().stream().filter(p -> needle.isEmpty() ||
                p.label().toLowerCase(Locale.ROOT).contains(needle) || (p.scalar() && p.end()-p.start()<2048 &&
                model.value(p).toLowerCase(Locale.ROOT).contains(needle))).toArray(AssetDocument.Part[]::new));
    }
    private void change() {
        var part=list.getSelectedValue();
        if (part==null || !part.scalar() || !current()) {status.setText("File changed. Load it again.");return;}
        String replacement=value.getText();
        var doc=editor.getDocument();
        var parsed=model;
        long id=++generation;
        apply.setEnabled(false);
        parsing=app.executeOnPooledThread(() -> {
            try {
                parsed.replace(part,replacement);
                app.invokeLater(() -> {
                    if (id!=generation || project.isDisposed()) return;
                    if (!current() || !doc.isWritable()) {status.setText("Changed or read-only. Load again.");return;}
                    WriteCommandAction.runWriteCommandAction(project,"Edit Hytale property",null,() -> {
                        if (current()) doc.replaceString(part.start(),part.end(),replacement);
                    });
                    load(first);
                });
            } catch (IllegalArgumentException e) {
                app.invokeLater(() -> { if (id==generation) {status.setText(e.getMessage());apply.setEnabled(true);} });
            }
        });
    }

    private final class Preview extends JPanel {
        private final List<Box> boxes=new ArrayList<>();
        private record Box(AssetDocument.Part part,Rectangle area,Color tint,String label) {}
        private double zoom=1.0;
        Preview() {
            setPreferredSize(new Dimension(360,160));
            addMouseWheelListener(e -> {
                zoom=Math.max(.3,Math.min(4,zoom*Math.pow(1.12,-e.getWheelRotation())));
                resizeView();
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    for (var box:boxes.reversed()) if (box.area.contains(e.getX()/zoom,e.getY()/zoom)) {
                        search.setText("");
                        list.setSelectedValue(box.part,true);
                        break;
                    }
                }
            });
        }
        void clear() { boxes.clear();repaint(); }
        void resizeView() {
            int width=350,height=140;
            for (var box:boxes) {
                width=Math.max(width,box.area.x+box.area.width+8);
                height=Math.max(height,box.area.y+box.area.height+8);
            }
            setPreferredSize(new Dimension((int)(width*zoom),(int)(height*zoom)));
            revalidate();repaint();
        }
        int number(String raw,String key,int fallback) {
            var m=Pattern.compile("(?:^|\\W)"+key+"\\s*:\\s*(-?\\d{1,5})\\b").matcher(raw);
            return m.find()?Math.min(4096,Math.max(-4096,Integer.parseInt(m.group(1)))):fallback;
        }
        void layoutModel() {
            boxes.clear();
            var parts=model.parts();
            Map<Integer,Map<String,String>> props=new HashMap<>();
            for (var p:parts) if (p.scalar() && p.end()-p.start()<1024)
                props.computeIfAbsent(p.parent(),k -> new HashMap<>()).put(p.label(),model.value(p));
            Map<Integer,Rectangle> rects=new HashMap<>();
            Map<Integer,Integer> offsets=new HashMap<>();
            for (int i=0;i<parts.size() && boxes.size()<1200;i++) {
                var p=parts.get(i);
                if (p.scalar()) continue;
                var data=props.getOrDefault(i,Map.of());
                if (Designer.this.ui) {
                    var base=rects.getOrDefault(p.parent(),new Rectangle(4,4,330,140));
                    boolean across="Left".equals(props.getOrDefault(p.parent(),Map.of()).get("LayoutMode"));
                    String anchor=data.getOrDefault("Anchor",data.getOrDefault("@Anchor",""));
                    int w=Math.max(16,number(anchor,"Width",across?100:base.width-12));
                    int h=Math.max(16,number(anchor,"Height",p.label().contains("Group")?100:28));
                    int offset=offsets.getOrDefault(p.parent(),0);
                    int x=base.x+number(anchor,"Left",6+(across?offset:0));
                    int y=base.y+number(anchor,"Top",(p.parent()<0?4:18)+(across?0:offset));
                    addBox(p,data,new Rectangle(x,y,w,h));
                    offsets.put(p.parent(),offset+(across?w:h)+5);
                    rects.put(i,new Rectangle(x,y,w,h));
                } else if (data.keySet().containsAll(Set.of("x","z","name"))) {
                    try {
                        int x=Integer.parseInt(data.get("x")),z=Integer.parseInt(data.get("z"));
                        if (Math.abs((long)x)<4096 && Math.abs((long)z)<4096)
                            boxes.add(new Box(p,new Rectangle(5*x,5*z,5,5),new Color(0xff606060 | (data.get("name").hashCode()&0x009f9f9f)), ""));
                    } catch (NumberFormatException ignored) { }
                }
            }
            if (!Designer.this.ui && !boxes.isEmpty()) {
                int dx=8-boxes.stream().mapToInt(b -> b.area.x).min().orElse(0);
                int dy=8-boxes.stream().mapToInt(b -> b.area.y).min().orElse(0);
                boxes.forEach(b -> b.area.translate(dx,dy));
            }
            resizeView();
        }
        private void addBox(AssetDocument.Part part,Map<String,String> data,Rectangle area) {
            var tint=new Color(48,84,107);
            var color=Pattern.compile("#[a-fA-F0-9]{6}").matcher(data.getOrDefault("Background",""));
            if (color.find()) tint=Color.decode(color.group());
            boxes.add(new Box(part,area,tint,data.getOrDefault("Text",part.label())));
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (boxes.isEmpty()) {
                g.drawString("Select an entry below to inspect its source.",8,24);return;
            }
            var graph=(Graphics2D)g.create();
            graph.scale(zoom,zoom);
            for (var box:boxes) {
                var r=box.area;
                graph.setColor(box.tint);
                graph.fill(r);
                graph.setColor(box.part==list.getSelectedValue()?Color.ORANGE:new Color(136,193,214));
                graph.draw(r);
                if (!box.label.isEmpty()) {
                    Shape previous=graph.getClip();
                    graph.clip(r);graph.setColor(Color.WHITE);
                    graph.drawString(box.label,r.x+4,r.y+14);
                    graph.setClip(previous);
                }
            }
            graph.dispose();
        }
    }
}
