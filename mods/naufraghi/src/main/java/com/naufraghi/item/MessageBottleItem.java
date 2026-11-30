package com.naufraghi.item;

import com.naufraghi.ModSounds;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * A message in a bottle: uncork it and you get the note of someone who was stranded here before you
 * (a few lines of their days, a hint, a warning) and the empty bottle.
 */
public class MessageBottleItem extends Item {
    /** How many different notes there are (lang naufraghi.note.<n>.title / .page1..). */
    public static final int NOTES = 12;
    /** Pages per note. */
    public static final int PAGES = 3;
    /** Title and signature of each note (book titles are plain text). */
    private static final String[][] SIGNED = {
            {"Giorno 3", "Marta R."}, {"Lo squalo", "Capitano Ferri"}, {"Acqua!", "Luca"}, {"Per chi trova", "Anonimo"},
            {"La zattera", "Gianni il mozzo"}, {"Le palme", "Dott.ssa Bianchi"}, {"La pinna", "Tommaso"}, {"Ultimo giorno", "E."},
            {"Il diario di bordo", "Nave Speranza"}, {"I granchi", "Pietro"}, {"Il sale", "Nonna Ada"}, {"La rotta", "Il cartografo"}};

    public MessageBottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            int n = server.getRandom().nextInt(NOTES) + 1;
            List<Filterable<Component>> pages = new ArrayList<>();
            for (int i = 1; i <= PAGES; i++) {
                pages.add(Filterable.passThrough(Component.translatable("naufraghi.note." + n + ".page" + i)));
            }
            ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
            String[] signed = SIGNED[(n - 1) % SIGNED.length];
            book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(signed[0]), signed[1], 2, pages, true));
            book.set(DataComponents.CUSTOM_NAME, Component.translatable("naufraghi.note.name"));
            // the note takes the bottle's place in the hand (set after use, so it is not overwritten), the empty bottle goes in the inventory
            ItemStack result = net.minecraft.world.item.ItemUtils.createFilledResult(stack, player, book);
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE), net.minecraft.util.Prediction.SERVER_ONLY);
            // one bottle in four has a treasure map rolled up with the note
            if (server.getRandom().nextInt(4) == 0) {
                ItemStack map = TreasureMaps.create(server, player.blockPosition());
                if (com.naufraghi.entity.Shark.DEBUG) {
                    com.naufraghi.Naufraghi.LOGGER.info("[bottle] treasure map: {}", map.isEmpty() ? "no treasure within 50 chunks" : "found");
                }
                if (!map.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(map, net.minecraft.util.Prediction.SERVER_ONLY);
                    player.sendOverlayMessage(Component.translatable("naufraghi.treasure.map").withStyle(net.minecraft.ChatFormatting.GOLD));
                }
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BOTTLE_CORK, SoundSource.PLAYERS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS.heldItemTransformedTo(result);
        }
        return InteractionResult.SUCCESS;
    }
}
