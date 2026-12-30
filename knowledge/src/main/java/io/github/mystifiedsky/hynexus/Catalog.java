package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.jar.JarFile;
import java.util.zip.*;
import org.objectweb.asm.*;

/** Read-only metadata from the selected game. Index keys include both file identity and modification time. */
public final class Catalog {
    private final Installation game;
    private final Map<Path,Index> indexes=new LinkedHashMap<>();
    private record Index(FileTime modified, long size, Object key, List<String> paths) {}
    public Catalog(Installation game) { this.game=game; }
    public static final Map<String,String> FILTERS=Map.of(
            "Game assets","","Server API","com/hypixel/hytale/","Items","Server/Item/Items/",
            "NPC roles","Server/NPC/Roles/","Prefabs","Server/Prefabs/","UI","Common/UI/Custom/",
            "Game data","Server/","Textures","Common/BlockTextures/");

    private synchronized List<String> paths(boolean api) throws IOException {
        Path path=api?game.server():game.assets();
        var attrs=Files.readAttributes(path,BasicFileAttributes.class);
        var old=indexes.get(path);
        if (old!=null && old.size==attrs.size() && old.modified.equals(attrs.lastModifiedTime()) &&
                Objects.equals(old.key,attrs.fileKey())) return old.paths;
        try (var z=new ZipFile(path.toFile())) {
            var list=new ArrayList<String>();
            for (var it=z.entries();it.hasMoreElements();) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                var e=it.nextElement();
                String name=e.getName();
                if (e.isDirectory() || !allowed(name) || api && (!name.startsWith("com/hypixel/hytale/") || !name.endsWith(".class"))) continue;
                if (list.size()>=500000) throw new IOException("Too many archive entries");
                list.add(name);
            }
            list.sort(String.CASE_INSENSITIVE_ORDER);
            var index=new Index(attrs.lastModifiedTime(),attrs.size(),attrs.fileKey(),List.copyOf(list));
            indexes.put(path,index);
            return index.paths;
        }
    }
    public static boolean allowed(String path) {
        return !path.isBlank() && path.length()<=512 && !path.contains("\\") && !path.startsWith("/") &&
                !path.contains("..") && !path.contains(":") && path.chars().noneMatch(Character::isISOControl);
    }
    public List<String> search(String category,String query) throws IOException {
        String root=FILTERS.get(category);
        if (root==null || query.length()>512) throw new IllegalArgumentException();
        boolean api=category.equals("Server API");
        String term=query.strip();
        if (api && term.startsWith("com.")) term=term.replace(".class","").replace('.','/');
        final String needle=term.toLowerCase(Locale.ROOT);
        return paths(api).stream().filter(n -> n.startsWith(root))
                .filter(n -> !category.equals("UI") || n.endsWith(".ui"))
                .filter(n -> n.toLowerCase(Locale.ROOT).contains(needle)).limit(100).toList();
    }

    public Map<String,Object> status() throws IOException {
        return Map.of("apiClasses",paths(true).size(),"assets",paths(false).size(),"version",version());
    }
    public String version() throws IOException {
        try (var jar=new JarFile(game.server().toFile())) {
            var manifest=jar.getManifest();
            String value=manifest==null?null:manifest.getMainAttributes().getValue("Implementation-Version");
            return value!=null && value.matches("[A-Za-z0-9._+-]{1,80}")?value:"unknown";
        }
    }
    public byte[] read(boolean api,String name,int limit) throws IOException {
        if (!allowed(name)) throw new IllegalArgumentException();
        try (var z=new ZipFile((api?game.server():game.assets()).toFile())) {
            var e=z.getEntry(name);
            if (e==null || e.isDirectory()) throw new IOException("Entry not found");
            if (e.getSize()>limit) throw new IOException("Entry exceeds preview limit");
            try (var in=z.getInputStream(e)) {
                byte[] bytes=in.readNBytes(limit+1);
                if (bytes.length>limit) throw new IOException("Entry exceeds preview limit");
                return bytes;
            }
        }
    }
    public String text(String name,int max) throws IOException {
        String lower=name.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".json") || lower.endsWith(".ui") || lower.endsWith(".lang") ||
                lower.endsWith(".blockymodel") || lower.endsWith(".blockyanim"))) throw new IOException("Unsupported text entry");
        return new String(read(false,name,max),StandardCharsets.UTF_8);
    }

    public List<String> members(String name) throws IOException {
        if (!name.endsWith(".class")) name=name.replace('.','/')+".class";
        if (!name.startsWith("com/hypixel/hytale/")) throw new IllegalArgumentException();
        byte[] bytes=read(true,name,8*1024*1024);
        var result=new ArrayList<String>();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            private boolean visible(int flags) {
                return (flags & (Opcodes.ACC_PUBLIC|Opcodes.ACC_PROTECTED))!=0 &&
                        (flags & Opcodes.ACC_SYNTHETIC)==0 && result.size()<300;
            }
            private String qualifier(int flags) {
                return ((flags&Opcodes.ACC_PUBLIC)!=0?"public ":"protected ")+((flags&Opcodes.ACC_STATIC)!=0?"static ":"");
            }
            @Override public void visit(int version,int flags,String type,String signature,String parent,String[] interfaces) {
                result.add(type.replace('/','.')+(parent==null?"":" extends "+parent.replace('/','.')));
                for (var i:interfaces) result.add("implements "+i.replace('/','.'));
            }
            @Override public FieldVisitor visitField(int flags,String name,String desc,String signature,Object constant) {
                if (visible(flags)) result.add(qualifier(flags)+Type.getType(desc).getClassName()+" "+name);
                return null;
            }
            @Override public MethodVisitor visitMethod(int flags,String name,String desc,String signature,String[] exceptions) {
                if (visible(flags)) {
                    String args=String.join(", ",Arrays.stream(Type.getArgumentTypes(desc)).map(Type::getClassName).toList());
                    result.add(qualifier(flags)+Type.getReturnType(desc).getClassName()+" "+name+"("+args+")");
                }
                return null;
            }
        },ClassReader.SKIP_CODE|ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
        return result;
    }
}
