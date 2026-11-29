package de.flugzeugmod.block;

import de.flugzeugmod.FlugzeugMod;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.state.property.Properties;

public final class ModBlocks {
    public static final Block LED_SCREEN = register("led_screen", LedScreenBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.BLACK)
                    .strength(1.5f, 6.0f)
                    .sounds(BlockSoundGroup.METAL)
                    // Leuchtet, solange der Bildschirm an ist …
                    .luminance(state -> state.get(LedScreenBlock.CHANNEL) == LedScreenBlock.OFF ? 0 : 12)
                    // … und wird dann immer in voller Helligkeit gezeichnet (wie echte LEDs bei Nacht)
                    .emissiveLighting((state, world, pos) -> state.get(LedScreenBlock.CHANNEL) != LedScreenBlock.OFF));

    public static final Item LED_SCREEN_ITEM = registerItem("led_screen", LED_SCREEN);

    /** Farben der LED-Streifen (Name -> Block). "rgb" ist der Regenbogen-Streifen mit Farbwechsel. */
    public static final String[] LED_STRIP_COLORS = {
            "white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow",
            "lime", "green", "cyan", "light_blue", "blue", "purple", "magenta", "pink", "rgb"};
    public static final Map<String, Block> LED_STRIPS = new LinkedHashMap<>();
    public static final Map<String, Item> LED_STRIP_ITEMS = new LinkedHashMap<>();

    static {
        for (String color : LED_STRIP_COLORS) {
            String name = "led_strip_" + color;
            Block strip = register(name, LedStripBlock::new, AbstractBlock.Settings.create()
                    .noCollision()
                    .nonOpaque()
                    .strength(0.1f)
                    .sounds(BlockSoundGroup.GLASS)
                    .luminance(state -> state.get(Properties.LIT) ? 10 : 0) // etwas weniger weißes Licht, damit der farbige Schein wirkt
                    .emissiveLighting((state, world, pos) -> state.get(Properties.LIT)));
            LED_STRIPS.put(color, strip);
            LED_STRIP_ITEMS.put(color, registerItem(name, strip));
        }
    }

    private ModBlocks() {
    }

    private static Block register(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, FlugzeugMod.id(name));
        Block block = factory.apply(settings.registryKey(key));
        return Registry.register(Registries.BLOCK, key, block);
    }

    private static Item registerItem(String name, Block block) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, FlugzeugMod.id(name));
        return Registry.register(Registries.ITEM, key, new BlockItem(block, new Item.Settings().registryKey(key)));
    }

    public static void init() {
    }
}
