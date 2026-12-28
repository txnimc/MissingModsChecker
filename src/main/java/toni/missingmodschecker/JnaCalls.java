package toni.missingmodschecker;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;

import java.awt.Color;
import java.awt.Window;

/** The calls into Windows. Only for {@link Jna}, which may load this class a second time, so it can't use the mod's other classes. */
public final class JnaCalls {
    private JnaCalls() {}

    public static String downloadsFolder() {
        Memory id = new Memory(16); // FOLDERID_Downloads, 374DE290-123F-4565-9164-39C4925E467B
        id.setInt(0, 0x374DE290);
        id.setShort(4, (short) 0x123F);
        id.setShort(6, (short) 0x4565);
        id.setLong(8, Long.reverseBytes(0x916439C4925E467BL));

        Function find = NativeLibrary.getInstance("shell32").getFunction("SHGetKnownFolderPath");
        PointerByReference path = new PointerByReference();
        int result = find.invokeInt(new Object[] {id, 0, null, path});
        Pointer text = path.getValue();
        try {
            if (result != 0) throw new IllegalStateException("SHGetKnownFolderPath returned " + result);
            return text.getWideString(0);
        } finally {
            NativeLibrary.getInstance("ole32").getFunction("CoTaskMemFree").invokeVoid(new Object[] {text});
        }
    }

    public static void darkTitleBar(Window window, Color bar, Color text) {
        Pointer hwnd = Native.getWindowPointer(window);
        Function set = NativeLibrary.getInstance("dwmapi").getFunction("DwmSetWindowAttribute");
        int failed = attribute(set, hwnd, 20, 1);           // DWMWA_USE_IMMERSIVE_DARK_MODE
        if (failed != 0) attribute(set, hwnd, 19, 1);       // the same before Windows 10 20H1
        attribute(set, hwnd, 35, colorRef(bar));            // DWMWA_CAPTION_COLOR, Windows 11 only
        attribute(set, hwnd, 36, colorRef(text));           // DWMWA_TEXT_COLOR
    }

    private static int attribute(Function set, Pointer hwnd, int attribute, int value) {
        return set.invokeInt(new Object[] {hwnd, attribute, new IntByReference(value), 4});
    }

    private static int colorRef(Color c) {
        return c.getRed() | c.getGreen() << 8 | c.getBlue() << 16;
    }
}
