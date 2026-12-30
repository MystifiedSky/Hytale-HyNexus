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
        info.add(buttons);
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
        panel.add(new JLabel("Double-click to complete. Output appears in Run or Debug."),BorderLayout.SOUTH);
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
        send.setEnabled(live);
        query.setEnabled(live);
        reload.setEnabled(live && s.phase.equals("Ready") && s.bridge.equals("Connected") && !s.busy.get());
        suggest();
    }
}
