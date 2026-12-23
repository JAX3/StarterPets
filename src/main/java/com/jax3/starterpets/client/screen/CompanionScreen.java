package com.jax3.starterpets.client.screen;

import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.Mode;
import com.jax3.starterpets.network.CompanionActionPayload;
import com.jax3.starterpets.network.CompanionActionPayload.Action;
import com.jax3.starterpets.network.CompanionListPayload;
import com.jax3.starterpets.network.RequestCompanionsPayload;
import com.jax3.starterpets.species.Ability;
import com.jax3.starterpets.species.CompanionSpecies;
import com.jax3.starterpets.species.SpeciesRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The player's companions: a list on the left, the chosen one in the middle, its level, friendship, personality and
 * ability on the right, and its orders along the bottom. Opened with the companion key (K).
 */
public final class CompanionScreen extends Screen {
    private static final int WIDTH = 390;
    private static final int HEIGHT = 236;
    private static final int LIST_W = 96;
    private static final int PREVIEW_W = 100;

    private CompanionListPayload list;
    private @Nullable UUID selected;
    private final List<Button> companionButtons = new ArrayList<>();
    private final List<Button> modeButtons = new ArrayList<>();
    private @Nullable Button passive;
    private @Nullable Button ability;
    private @Nullable Button summon;
    private @Nullable Button store;
    private @Nullable EditBox rename;
    private int refreshIn = 20;

    public CompanionScreen(CompanionListPayload list) {
        super(Component.translatable("starterpets.companions.title"));
        this.list = list;
        if (!list.companions().isEmpty()) selected = list.companions().get(0).uuid();
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    /** New data from the server: keep the selection if it still exists. */
    public void refresh(CompanionListPayload payload) {
        boolean sameList = payload.companions().stream().map(CompanionListPayload.View::uuid).toList()
                .equals(list.companions().stream().map(CompanionListPayload.View::uuid).toList());
        list = payload;
        if (selected == null || view() == null) selected = list.companions().isEmpty() ? null : list.companions().get(0).uuid();
        if (!sameList) rebuildWidgets();
        else updateButtons();
    }

    private CompanionListPayload.@Nullable View view() {
        for (CompanionListPayload.View v : list.companions()) if (v.uuid().equals(selected)) return v;
        return null;
    }

    @Override
    protected void init() {
        int x = left(), y = top();
        companionButtons.clear();
        modeButtons.clear();
        List<CompanionListPayload.View> views = list.companions();
        for (int i = 0; i < views.size() && i < 10; i++) {
            CompanionListPayload.View v = views.get(i);
            companionButtons.add(addRenderableWidget(Button.builder(Companions.displayName(v.data()), b -> select(v.uuid()))
                    .bounds(x + 6, y + 20 + i * 19, LIST_W - 6, 18).build()));
        }
        int bx = x + LIST_W + 8, by = y + HEIGHT - 46;
        Action[] modes = {Action.FOLLOW, Action.SIT, Action.STAY, Action.WANDER, Action.GUARD};
        int bw = (WIDTH - LIST_W - 12) / 5;
        for (int i = 0; i < modes.length; i++) {
            Action action = modes[i];
            modeButtons.add(addRenderableWidget(Button.builder(Component.translatable(action.mode().translationKey()), b -> send(action))
                    .bounds(bx + i * bw, by, bw - 2, 20).build()));
        }
        int bw4 = (WIDTH - LIST_W - 12) / 4;
        passive = addRenderableWidget(Button.builder(Component.empty(), b -> send(Action.TOGGLE_PASSIVE)).bounds(bx, by + 22, bw4 - 2, 20).build());
        ability = addRenderableWidget(Button.builder(Component.translatable("starterpets.companions.ability"), b -> send(Action.ABILITY))
                .bounds(bx + bw4, by + 22, bw4 - 2, 20).build());
        summon = addRenderableWidget(Button.builder(Component.translatable("starterpets.companions.summon"), b -> send(Action.SUMMON))
                .bounds(bx + bw4 * 2, by + 22, bw4 - 2, 20).build());
        store = addRenderableWidget(Button.builder(Component.translatable("starterpets.companions.store"), b -> send(Action.STORE))
                .bounds(bx + bw4 * 3, by + 22, bw4 - 2, 20).build());
        rename = new EditBox(font, x + LIST_W + PREVIEW_W + 16, y + 18, 120, 14, Component.translatable("starterpets.companions.rename"));
        rename.setMaxLength(Companions.MAX_NAME);
        CompanionListPayload.View v = view();
        if (v != null) rename.setValue(v.data().name);
        addRenderableWidget(rename);
        updateButtons();
    }

    private void select(UUID uuid) {
        selected = uuid;
        CompanionListPayload.View v = view();
        if (rename != null && v != null) rename.setValue(v.data().name);
        updateButtons();
    }

    private void send(Action action) {
        if (selected == null) return;
        ClientPacketDistributor.sendToServer(new CompanionActionPayload(Optional.of(selected), action, ""));
    }

    private void updateButtons() {
        CompanionListPayload.View v = view();
        List<CompanionListPayload.View> views = list.companions();
        for (int i = 0; i < companionButtons.size(); i++) companionButtons.get(i).active = !views.get(i).uuid().equals(selected);
        boolean here = v != null && (v.status() == CompanionListPayload.Status.NEARBY);
        Mode[] modes = {Mode.FOLLOW, Mode.SIT, Mode.STAY, Mode.WANDER, Mode.GUARD};
        for (int i = 0; i < modeButtons.size(); i++) modeButtons.get(i).active = here && v.data().mode != modes[i];
        if (passive != null) {
            passive.active = here;
            passive.setMessage(Component.translatable(v != null && v.data().passive ? "starterpets.companions.passive_on" : "starterpets.companions.passive_off"));
        }
        Optional<CompanionSpecies> species = v == null ? Optional.empty() : SpeciesRegistry.client().get(v.data().species);
        if (ability != null) ability.active = here && species.flatMap(CompanionSpecies::active).isPresent() && v.abilityReadyIn() == 0;
        if (summon != null) summon.active = v != null && v.status() != CompanionListPayload.Status.KNOCKED_OUT;
        if (store != null) store.active = v != null && v.status() != CompanionListPayload.Status.STORED && v.status() != CompanionListPayload.Status.KNOCKED_OUT;
        if (rename != null) rename.active = v != null;
    }

    @Override
    public void tick() {
        super.tick();
        UiParts.tickPreviews();
        if (--refreshIn <= 0) {
            refreshIn = 20;
            ClientPacketDistributor.sendToServer(new RequestCompanionsPayload(false));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (rename != null && rename.isFocused() && (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN
                || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)) {
            if (selected != null) {
                ClientPacketDistributor.sendToServer(new CompanionActionPayload(Optional.of(selected), Action.RENAME, rename.getValue()));
            }
            rename.setFocused(false);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = left(), y = top();
        UiParts.panel(g, x, y, WIDTH, HEIGHT);
        UiParts.inset(g, x + 4, y + 16, LIST_W, HEIGHT - 20);
        UiParts.inset(g, x + LIST_W + 8, y + 16, PREVIEW_W, HEIGHT - 66);
        UiParts.inset(g, x + LIST_W + PREVIEW_W + 12, y + 16, WIDTH - LIST_W - PREVIEW_W - 16, HEIGHT - 66);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x = left(), y = top();
        g.text(font, title, x + 6, y + 5, UiParts.GOLD, false);
        Component keys = Component.translatable("starterpets.companions.hint");
        g.text(font, keys, x + WIDTH - 6 - font.width(keys), y + 5, UiParts.MUTED, false);
        // Status dots beside the list.
        List<CompanionListPayload.View> views = list.companions();
        for (int i = 0; i < companionButtons.size(); i++) {
            Button b = companionButtons.get(i);
            int colour = statusColour(views.get(i).status());
            g.fill(b.getX() + b.getWidth() - 7, b.getY() + 6, b.getX() + b.getWidth() - 3, b.getY() + 10, colour);
        }
        CompanionListPayload.View v = view();
        if (v == null) {
            UiParts.wrapped(g, font, Component.translatable("starterpets.companions.none"), x + LIST_W + 14, y + 24,
                    WIDTH - LIST_W - 24, UiParts.MUTED);
            return;
        }
        CompanionData data = v.data();
        CompanionSpecies species = SpeciesRegistry.client().get(data.species).orElse(null);
        // Preview: the companion itself when it's loaded nearby, else a stand-in of its kind.
        int px = x + LIST_W + 8;
        LivingEntity shown = null;
        Minecraft mc = Minecraft.getInstance();
        if (v.entityId() >= 0 && mc.level != null) {
            Entity e = mc.level.getEntity(v.entityId());
            if (e instanceof LivingEntity living) shown = living;
        }
        if (shown == null && species != null) shown = UiParts.preview(species, data.colour);
        if (shown != null) UiParts.entity(g, shown, px, y + 18, px + PREVIEW_W, y + HEIGHT - 70, a);
        Component status = Component.translatable("starterpets.status." + v.status().name().toLowerCase(java.util.Locale.ROOT));
        if (v.status() == CompanionListPayload.Status.KNOCKED_OUT) {
            status = Component.translatable("starterpets.status.knocked_out_for", (v.knockedOutFor() + 19) / 20);
        }
        g.text(font, status, px + (PREVIEW_W - font.width(status)) / 2, y + HEIGHT - 62, statusColour(v.status()), false);

        // Details.
        int rx = x + LIST_W + PREVIEW_W + 16, ry = y + 36;
        int rw = WIDTH - LIST_W - PREVIEW_W - 24;
        g.text(font, Component.translatable(CompanionSpecies.nameKey(data.species)), rx + 124, y + 21, UiParts.MUTED, false);
        g.text(font, Component.translatable("starterpets.companions.level", data.level), rx, ry, UiParts.GOLD, false);
        int need = Companions.xpForNextLevel(data.level);
        UiParts.bar(g, rx + 46, ry + 1, rw - 46, 7, data.xp / (float) need, 0xFF7FD67F);
        ry += 11;
        g.text(font, Component.translatable("starterpets.companions.friendship", data.friendship), rx, ry, UiParts.TEXT, false);
        UiParts.bar(g, rx + 80, ry + 1, rw - 80, 7, data.friendship / 100f, 0xFFE06A9C);
        ry += 11;
        if (v.health() >= 0) {
            g.text(font, Component.translatable("starterpets.companions.health", Math.round(v.health()), Math.round(v.maxHealth())), rx, ry, UiParts.TEXT, false);
            UiParts.bar(g, rx + 80, ry + 1, rw - 80, 7, v.health() / Math.max(1, v.maxHealth()), 0xFFE0605A);
            ry += 11;
        }
        g.text(font, Component.translatable("starterpets.companions.personality",
                Component.translatable(data.personality.translationKey())), rx, ry, UiParts.TEXT, false);
        ry += 10;
        g.text(font, Component.translatable("starterpets.companions.mode", Component.translatable(data.mode.translationKey())), rx, ry, UiParts.TEXT, false);
        ry += 10;
        if (data.favourite != null) {
            g.text(font, Component.translatable("starterpets.companions.favourite"), rx, ry + 4, UiParts.TEXT, false);
            g.item(new ItemStack(data.favourite), rx + font.width(Component.translatable("starterpets.companions.favourite")) + 3, ry);
            ry += 18;
        }
        ry += 2;
        if (species != null && species.active().isPresent()) {
            Ability active = species.active().get();
            Component ready = v.abilityReadyIn() > 0
                    ? Component.translatable("starterpets.companions.ready_in", (v.abilityReadyIn() + 19) / 20).withStyle(ChatFormatting.RED)
                    : Component.translatable("starterpets.companions.ready").withStyle(ChatFormatting.GREEN);
            g.text(font, Component.translatable(active.name()).withStyle(ChatFormatting.BOLD).append(" ").append(ready), rx, ry, UiParts.GOLD, false);
            ry = UiParts.wrapped(g, font, Component.translatable(active.name() + ".desc"), rx + 4, ry + 10, rw - 4, UiParts.TEXT);
        }
        if (species != null) {
            for (Ability p : species.passives()) {
                if (ry > y + HEIGHT - 70) break;
                g.text(font, Component.translatable(p.name()).withStyle(ChatFormatting.BOLD), rx, ry + 2, UiParts.MUTED, false);
                ry += 11;
            }
        }
    }

    private static int statusColour(CompanionListPayload.Status status) {
        return switch (status) {
            case NEARBY -> UiParts.GOOD;
            case AWAY -> UiParts.GOLD;
            case STORED -> UiParts.MUTED;
            case KNOCKED_OUT -> UiParts.BAD;
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
