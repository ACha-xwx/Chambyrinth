package com.chambyrinth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SaveJsonTest {
    @Test void nestedValuesAndEscapesRoundTrip() {
        var root = new LinkedHashMap<String,Object>();
        root.put("引号\"与换行\n", "转机 🌀 /\\\r\n\t\b\f\0");
        root.put("numbers", List.of(Long.MIN_VALUE, Long.MAX_VALUE, -1.25, 1e-22));
        root.put("nested", List.of(true, false, Map.of("纸条", "阿禾")));
        root.put("missing", null);
        var restored = assertInstanceOf(LinkedHashMap.class, SaveJson.parse(SaveJson.write(root)));
        assertInstanceOf(ArrayList.class, restored.get("numbers"));
        assertEquals(root, restored);
        assertEquals("家/", SaveJson.parse("\"\\u5bb6\\/\""));
        assertEquals(-1250.0, SaveJson.parse(" \t-1.25E+3\n"));
        assertNull(SaveJson.parse("null"));
    }

    @Test void malformedOrAmbiguousInputIsRejected() {
        for (String json : List.of("", "{", "[1,", "[1,]", "{\"x\":}", "{\"x\":1,}", "true false",
                "false!", "{\"a\":null,\"a\":2}", "01", "+1", "1.", "1e-", ".2", "1e900",
                "\"unclosed", "\"\\x\"", "\"\\u14\"", "\"\n\"", "[".repeat(300)))
            assertThrows(IllegalArgumentException.class, () -> SaveJson.parse(json), json);
        assertThrows(IllegalArgumentException.class, () -> SaveJson.write(Double.NaN));
    }
}
