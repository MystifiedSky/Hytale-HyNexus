package io.github.mystifiedsky.hynexus;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class OutlineTest {
    @Test public void jsonPreservesBytesOutsideEditedRange() {
        String raw="{\n \"unknown\": [1,null,{\"label\":\"a\\\"b\"}], \"x\":-12.50 }";
        var doc=AssetDocument.read(raw,false);
        var x=doc.parts().getLast();
        assertEquals(raw.replace("-12.50","7"),doc.replace(x,"7"));
        assertThrows(IllegalArgumentException.class,()->doc.replace(x,"0,\"hidden\":4"));
        assertThrows(IllegalArgumentException.class,()->AssetDocument.read("{\"x\":1,}",false));
    }
    @Test public void uiRangesPreserveCommentsAndStrings() {
        String raw="// keep\nGroup #Root { Label { Text: \"};\"; Anchor: (Width: 30, Top: 5); } }";
        var doc=AssetDocument.read(raw,true);
        assertEquals(4,doc.count());
        assertEquals(raw.replace("30","70"),doc.replace(doc.parts().getLast(),"(Width: 70, Top: 5)"));
        assertThrows(IllegalArgumentException.class,()->AssetDocument.read("Label { Text: (",true));
    }
    @Test public void pageRetainsGlobalOffsets() {
        String raw="["+"0,".repeat(AssetDocument.PAGE_SIZE)+"123]";
        var doc=AssetDocument.page(raw,false,AssetDocument.PAGE_SIZE);
        assertEquals(2,doc.parts().size());
        assertEquals("123",doc.value(doc.parts().getLast()));
        assertTrue(doc.replace(doc.parts().getLast(),"42").endsWith(",42]"));
    }
    @Test public void suggestionsUseSubcommands() {
        var state=new Bridge.State("Ready",List.of("help","update","update check","update download"));
        assertEquals(List.of("update check"),state.suggest("/UPDATE c"));
    }
}
