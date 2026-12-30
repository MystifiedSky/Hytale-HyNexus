package io.github.mystifiedsky.hynexus;

import java.util.*;
import java.util.regex.Pattern;

/** A source outline with UTF-16 ranges. Never reserialize the rest of a document. */
public final class AssetDocument {
    public record Part(String label, int start, int end, int depth, int parent, boolean scalar) {
        @Override public String toString() { return "  ".repeat(Math.min(depth,12))+label; }
    }
    private static final Pattern VALUE=Pattern.compile("true|false|null|-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?|\"(?:[^\"\\\\\\p{Cntrl}]|\\\\(?:[\"\\\\/bfnrt]|u[0-9A-Fa-f]{4}))*+\"");
    public static final int PAGE_SIZE=20000;
    private int first,total;
    public int count() {return total;}
    private final String text;
    private final boolean ui;
    private final List<Part> parts=new ArrayList<>();
    private int pos;

    private AssetDocument(String text,boolean ui) { this.text=text; this.ui=ui; }
    public static AssetDocument read(String text,boolean ui) {
        return page(text,ui,0);
    }
    public static AssetDocument page(String text,boolean ui,int first) {
        if (first<0) throw new IllegalArgumentException("Invalid page");
        if (text.length()>32*1024*1024) throw new IllegalArgumentException("Document exceeds 32 MiB character limit");
        var doc=new AssetDocument(text,ui);
        doc.first=first;
        if (ui) doc.elements(-1,0);
        else {
            doc.skip();
            doc.json("Root",-1,0);
            doc.skip();
            if (doc.pos!=text.length()) throw doc.error("Unexpected trailing input");
        }
        return doc;
    }
    public List<Part> parts() { return Collections.unmodifiableList(parts); }
    public String value(Part p) { return text.substring(p.start(),p.end()); }
    public String replace(Part part,String replacement) {
        if (!part.scalar() || replacement.isBlank() || replacement.length()>8192) throw error("Invalid scalar");
        if (!ui && !VALUE.matcher(replacement).matches()) throw error("Enter a JSON string, number, boolean or null");
        String result=text.substring(0,part.start())+replacement+text.substring(part.end());
        var after=page(result,ui,first);
        if (total!=after.total) throw error("Only one property can be changed at a time");
        return result;
    }
    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message+" at offset "+pos);
    }
    private char peek() { return pos<text.length()?text.charAt(pos):0; }
    private boolean take(char c) { if(peek()!=c) return false;pos++;return true; }
    private void skip() {
        while (pos<text.length()) {
            if (Character.isWhitespace(peek()) || (pos==0 && peek()=='\ufeff')) pos++;
            else if (ui && text.startsWith("//",pos)) {
                int end=text.indexOf('\n',pos);
                pos=end<0?text.length():end+1;
            } else if (ui && text.startsWith("/*",pos)) {
                int end=text.indexOf("*/",pos+2);
                if (end<0) throw error("Unclosed comment");
                pos=end+2;
            } else return;
        }
    }
    private void quoted() {
        char quote=peek();
        pos++;
        while (pos<text.length()) {
            if (take(quote)) return;
            if (take('\\')) { if (pos<text.length()) pos++; }
            else pos++;
        }
        throw error("Unclosed string");
    }
    private int add(String label,int start,int end,int depth,int parent,boolean scalar) {
        if (depth>96) throw error("Outline capacity exceeded");
        if ((total&1023)==0 && Thread.currentThread().isInterrupted()) throw error("Cancelled");
        int id=total++;
        if (id<first || id-first>=PAGE_SIZE) return -1;
        parts.add(new Part(label.length()>150?label.substring(0,150):label,start,end,depth,parent,scalar));
        return parts.size()-1;
    }
    private void finish(int index) {
        if (index<0) return;
        Part p=parts.get(index);
        parts.set(index,new Part(p.label(),p.start(),pos,p.depth(),p.parent(),false));
    }
    private void json(String label,int parent,int depth) {
        skip();
        int start=pos;
        boolean object=peek()=='{';
        if (object || peek()=='[') {
            char close=object?'}':']';
            int id=add(label,start,0,depth,parent,false);
            pos++;
            skip();
            int number=0;
            if (!take(close)) while (true) {
                String key;
                if (object) {
                    if (peek()!='"') throw error("Expected a quoted key");
                    int keyStart=pos;
                    quoted();
                    if (!VALUE.matcher(text).region(keyStart,pos).matches()) throw error("Invalid key");
                    key=text.substring(keyStart+1,pos-1);
                    skip();
                    if (!take(':')) throw error("Expected a colon");
                } else key="["+(number++)+"]";
                json(key,id,depth+1);
                skip();
                if (take(close)) break;
                if (!take(',')) throw error("Expected a comma");
                skip();
            }
            finish(id);
        } else {
            if (peek()=='"') quoted();
            else while (pos<text.length() && ",]} \t\r\n".indexOf(peek())<0) pos++;
            if (!VALUE.matcher(text).region(start,pos).matches()) throw error("Invalid JSON value");
            add(label,start,pos,depth,parent,true);
        }
    }

    private void elements(int parent,int depth) {
        while (true) {
            skip();
            if (pos==text.length()) {
                if (depth!=0) throw error("Unclosed element");
                return;
            }
            if (take('}')) {
                if (depth==0) throw error("Unexpected closing brace");
                take(';');
                return;
            }
            int start=pos, sep=-1;
            var nesting=new ArrayDeque<Character>();
            while (pos<text.length()) {
                char c=peek();
                if (c=='"' || c=='\'') { quoted(); continue; }
                if (c=='/' && (text.startsWith("//",pos)||text.startsWith("/*",pos))) {skip();continue;}
                if (nesting.isEmpty()) {
                    if ((c==':'||c=='=') && sep<0) sep=pos;
                    if (c==';'||c=='{'||c=='}') break;
                }
                if (c=='('||c=='['||c=='{') {
                    if (nesting.size()>96) throw error("Nesting limit");
                    nesting.push(c=='('?')':c=='['?']':'}');
                } else if (c==')'||c==']'||c=='}') {
                    if (nesting.isEmpty()||nesting.pop()!=c) throw error("Mismatched delimiter");
                }
                pos++;
            }
            if (!nesting.isEmpty()) throw error("Unbalanced property");
            if (peek()=='{') {
                String header=text.substring(start,pos).strip();
                if (header.isEmpty()) throw error("Missing element type");
                int id=add(header,start,0,depth,parent,false);
                pos++;
                elements(id,depth+1);
                finish(id);
            } else if (peek()==';') {
                if (sep>=0) {
                    int value=sep+1;
                    while(value<pos && Character.isWhitespace(text.charAt(value))) value++;
                    if (value==pos) throw error("Empty property");
                    add(text.substring(start,sep).strip(),value,pos,depth,parent,true);
                } else if (pos>start) add(text.substring(start,pos).strip(),start,pos,depth,parent,false);
                pos++;
            } else throw error("Missing semicolon or opening brace");
        }
    }
}
