import io.github.mystifiedsky.hynexus.AssetDocument;
import java.util.zip.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

class ArchiveCheck {
    public static void main(String[] args) throws IOException {
        try (var archive=new ZipFile(System.getenv("HYTALE_HOME")+"/Assets.zip")) {
            for (String filter : new String[]{".ui",".prefab.json","Server/NPC/Roles/"}) {
                int accepted=0,failed=0,large=0;
                var files=archive.stream().filter(e -> !e.isDirectory() && (filter.startsWith(".") ?
                        e.getName().endsWith(filter) : e.getName().startsWith(filter) && e.getName().endsWith(".json"))).toList();
                for (var file:files) {
                    try (var input=archive.getInputStream(file)) {
                        if (file.getSize()>32*1024*1024) {large++;continue;}
                        var doc=AssetDocument.read(new String(input.readAllBytes(),StandardCharsets.UTF_8),filter.equals(".ui"));
                        if (doc.parts().isEmpty()) throw new IllegalArgumentException("Empty");
                        accepted++;
                    } catch (IllegalArgumentException e) {
                        if (failed++<4) System.out.println(file.getName()+" "+e.getMessage());
                    }
                }
                System.out.printf("%s accepted=%d rejected=%d oversized=%d%n",filter,accepted,failed,large);
                if(accepted==0) throw new AssertionError(filter);
            }
        }
    }
}
