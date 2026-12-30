package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.util.*;

/** Read-only lookups shared by the IDE and stdio front ends. */
public final class Lookups {
    public static final Map<String,String> TOOLS=Map.ofEntries(
            Map.entry("search_game_data","Search installed Server/ asset paths for a substring."),
            Map.entry("get_class_details","List public and protected JVM signatures for a fully qualified Hytale class or exact class path."),
            Map.entry("get_game_item","Inspect an exact Server/Item/Items/*.json archive entry."),
            Map.entry("get_npc_definition","Inspect an exact Server/NPC/Roles/*.json archive entry."),
            Map.entry("inspect_prefab","Summarize an exact Server/Prefabs/*.prefab.json archive entry."),
            Map.entry("get_ui_element_tree","List component headers and hierarchy depths for an exact Common/UI/Custom/*.ui entry."),
            Map.entry("get_ui_diagnostics","Check strings, delimiters and statement boundaries of a Common/UI/Custom/*.ui entry."),
            Map.entry("find_ui_templates","List local template declarations for a Common/UI/Custom/*.ui entry."),
            Map.entry("get_index_status","Count entries indexed from the selected installation."),
            Map.entry("get_server_compatibility","Compare the running tools JVM with the installed Hytale main class file version."));
    private final Catalog catalog;
    public Lookups(Catalog catalog) {this.catalog=catalog;}
    public static boolean noQuery(String name) {
        return "get_index_status".equals(name) || "get_server_compatibility".equals(name);
    }
    public Map<String,?> lookup(String name,String query) throws IOException {
        if (!TOOLS.containsKey(name) || query.length()>512 || !noQuery(name) && query.isBlank()) throw new IllegalArgumentException();
        return switch (name) {
            case "get_index_status" -> catalog.status();
            case "get_server_compatibility" -> {
                var bytes=catalog.read(true,"com/hypixel/hytale/Main.class",2*1024*1024);
                if (bytes.length<8 || java.nio.ByteBuffer.wrap(bytes).getInt()!=0xcafebabe) throw new IOException();
                int required=Short.toUnsignedInt(java.nio.ByteBuffer.wrap(bytes).getShort(6))-44;
                int current=Runtime.version().feature();
                yield Map.of("classFileJava",required,"toolsJava",current,"canReadClassVersion",current>=required);
            }
            case "search_game_data" -> Map.of("paths",catalog.search("Game data",query));
            case "get_class_details" -> Map.of("signatures",catalog.members(query));
            case "get_game_item","get_npc_definition","inspect_prefab" -> {
                String prefix=switch (name) {
                    case "get_game_item" -> "Server/Item/Items/";
                    case "get_npc_definition" -> "Server/NPC/Roles/";
                    default -> "Server/Prefabs/";
                };
                boolean prefab=name.equals("inspect_prefab");
                if (!query.startsWith(prefix) || !query.endsWith(prefab?".prefab.json":".json")) throw new IllegalArgumentException();
                String raw=catalog.text(query,prefab?32*1024*1024:2*1024*1024);
                var doc=AssetDocument.read(raw,false);
                Map<String,String> fields=new LinkedHashMap<>();
                for (var part:doc.parts()) {
                    if (part.depth()!=1 || fields.size()>=80 || !part.label().matches("[A-Za-z0-9_@.-]{1,80}")) continue;
                    if (part.label().toLowerCase(Locale.ROOT).matches(".*(?:key|password|token|secret|credential).*")) continue;
                    fields.put(part.label(),part.scalar() && part.end()-part.start()<=160 ? doc.value(part) :
                            part.scalar()?"(large value)":raw.charAt(part.start())=='['?"(array)":"(object)");
                }
                yield Map.of("entries",doc.count(),"topLevel",fields,"path",query);
            }
            default -> {
                if (!query.startsWith("Common/UI/Custom/") || !query.endsWith(".ui")) throw new IllegalArgumentException();
                AssetDocument doc;
                try {doc=AssetDocument.read(catalog.text(query,2*1024*1024),true);}
                catch (IllegalArgumentException e) {
                    if (name.equals("get_ui_diagnostics")) yield Map.of("diagnostics",List.of(e.getMessage()));
                    throw e;
                }
                if (name.equals("get_ui_diagnostics")) yield Map.of("diagnostics",List.of(),"entries",doc.count());
                boolean templates=name.equals("find_ui_templates");
                var nodes=doc.parts().stream().filter(p -> templates ? p.label().startsWith("@") : !p.scalar())
                        .limit(200).map(p -> Map.of("label",p.label(),"offset",p.start(),"depth",p.depth())).toList();
                yield Map.of("nodes",nodes,"entries",doc.count());
            }
        };
    }
}
