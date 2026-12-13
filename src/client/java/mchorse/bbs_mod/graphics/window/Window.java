package mchorse.bbs_mod.graphics.window;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import mchorse.bbs_mod.data.DataParser;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.InputQuirks;
import org.joml.Vector2d;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.nio.DoubleBuffer;

public class Window
{
    private static int verticalScroll;
    private static long lastScroll;
    private static double lastCursorX;
    private static double lastCursorY;
    private static boolean hasCursorPosition;

    public static long getWindow()
    {
        return Minecraft.getInstance().getWindow().handle();
    }

    public static void setVerticalScroll(int scroll)
    {
        verticalScroll = scroll;
        lastScroll = System.currentTimeMillis();
    }

    public static int getVerticalScroll()
    {
        if (lastScroll + 5 < System.currentTimeMillis())
        {
            return 0;
        }

        return verticalScroll;
    }

    public static boolean isMouseButtonPressed(int mouse)
    {
        int button = BBSInput.toNativeMouseButton(mouse);

        return button >= 0 && GLFW.glfwGetMouseButton(getWindow(), button) == GLFW.GLFW_PRESS;
    }

    public static boolean isCtrlPressed()
    {
        com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();

        if (InputConstants.isKeyDown(window, InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(window, InputConstants.KEY_RCONTROL))
        {
            return true;
        }

        /* On macOS the edit shortcut key is Command, which matches InputQuirks' Ctrl-to-Cmd replacement. */
        return InputQuirks.REPLACE_CTRL_KEY_WITH_CMD_KEY && (InputConstants.isKeyDown(window, InputConstants.KEY_LSUPER) || InputConstants.isKeyDown(window, InputConstants.KEY_RSUPER));
    }

    public static boolean isShiftPressed()
    {
        com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();

        return InputConstants.isKeyDown(window, InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(window, InputConstants.KEY_RSHIFT);
    }

    public static boolean isAltPressed()
    {
        com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();

        return InputConstants.isKeyDown(window, InputConstants.KEY_LALT) || InputConstants.isKeyDown(window, InputConstants.KEY_RALT);
    }

    public static boolean isKeyPressed(int key)
    {
        return key >= 0 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
    }

    public static boolean isCursorDisabled()
    {
        return GLFW.glfwGetInputMode(getWindow(), GLFW.GLFW_CURSOR) == GLFW.GLFW_CURSOR_DISABLED;
    }

    public static String getClipboard()
    {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    public static MapType getClipboardMap()
    {
        BaseType data = parseClipboard(getClipboard());

        return data instanceof MapType map ? map : null;
    }

    /**
     * Get a data map from clipboard with verification key.
     */
    public static MapType getClipboardMap(String verificationKey)
    {
        MapType data = getClipboardMap();

        return data != null && data.getBool(verificationKey) ? data : null;
    }

    public static ListType getClipboardList()
    {
        BaseType data = parseClipboard(getClipboard());

        return data instanceof ListType list ? list : null;
    }

    private static BaseType parseClipboard(String text)
    {
        try
        {
            return text == null ? null : DataParser.parse(text);
        }
        catch (RuntimeException e)
        {
            return null;
        }
    }

    public static void setClipboard(String string)
    {
        Minecraft.getInstance().keyboardHandler.setClipboard(string);
    }

    public static void setClipboard(BaseType data)
    {
        if (data != null)
        {
            setClipboard(DataToString.toString(data, true));
        }
    }

    /**
     * Save given data to clipboard with a verification key that could be
     * used in {@link #getClipboardMap(String)} to decode data.
     */
    public static void setClipboard(MapType data, String verificationKey)
    {
        if (data != null)
        {
            data.putBool(verificationKey, true);
        }

        setClipboard(data);
    }

    public static void moveCursor(double x, double y)
    {
        GLFW.glfwSetCursorPos(getWindow(), x, y);
    }

    public static Vector2d getCursor()
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            DoubleBuffer x = stack.mallocDouble(1);
            DoubleBuffer y = stack.mallocDouble(1);

            GLFW.glfwGetCursorPos(getWindow(), x, y);

            return new Vector2d(x.get(0), y.get(0));
        }
    }

    public static double getCursorX()
    {
        try (MemoryStack stack = MemoryStack.stackPush())
        {
            DoubleBuffer x = stack.mallocDouble(1);
            DoubleBuffer y = stack.mallocDouble(1);

            GLFW.glfwGetCursorPos(getWindow(), x, y);

            return x.get(0);
        }
    }

    public static void setCursorDisabled(boolean disabled)
    {
        long window = getWindow();

        GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, disabled ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL);
        hasCursorPosition = false;
    }

    public static void consumeMouseDelta(Vector2f delta)
    {
        delta.zero();

        long window = getWindow();

        if (!Minecraft.getInstance().isWindowActive() || GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR) != GLFW.GLFW_CURSOR_DISABLED)
        {
            hasCursorPosition = false;

            return;
        }

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            DoubleBuffer x = stack.mallocDouble(1);
            DoubleBuffer y = stack.mallocDouble(1);

            GLFW.glfwGetCursorPos(window, x, y);

            double currentX = x.get(0);
            double currentY = y.get(0);

            if (hasCursorPosition)
            {
                delta.set((float) (currentX - lastCursorX), (float) (currentY - lastCursorY));
            }

            lastCursorX = currentX;
            lastCursorY = currentY;
            hasCursorPosition = true;
        }
    }

    public static CursorType getStandardCursor(int shape)
    {
        return switch (shape)
        {
            case BBSInput.IBEAM_CURSOR -> CursorTypes.IBEAM;
            case BBSInput.CROSSHAIR_CURSOR -> CursorTypes.CROSSHAIR;
            case BBSInput.HAND_CURSOR -> CursorTypes.POINTING_HAND;
            case BBSInput.HRESIZE_CURSOR -> CursorTypes.RESIZE_EW;
            case BBSInput.VRESIZE_CURSOR -> CursorTypes.RESIZE_NS;
            default -> CursorTypes.ARROW;
        };
    }

    public static void setStandardCursor(int shape)
    {
        if (isCursorDisabled())
        {
            return;
        }

        Minecraft.getInstance().getWindow().selectCursor(getStandardCursor(shape));
    }

    public static void resetCursor()
    {
        setStandardCursor(BBSInput.ARROW_CURSOR);
    }
}
