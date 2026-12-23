package com.jax3.starterpets.client.screen;

import com.jax3.starterpets.network.ClaimStarterPayload;
import com.jax3.starterpets.species.Ability;
import com.jax3.starterpets.species.CompanionSpecies;
import com.jax3.starterpets.species.SpeciesRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Picking a starter: every starter species on the left, the chosen one turning in the middle with what it's good at,
 * its abilities and how it can evolve on the right, and a name box with the claim button at the bottom. Arrows under
 * the preview pick its colour, for the starters whose mob comes in more than one. Claiming is for good, so the button
 * asks for a second click.
 */
public final class StarterScreen extends Screen {
    private static final int WIDTH = 380;
    private static final int HEIGHT = 230;
    private static final int LIST_W = 84;
    private static final int PREVIEW_W = 104;
    /** Where the colour row sits, at the bottom of the preview. */
    private static final int COLOUR_Y = 112;

    private final List<Identifier> starters = new ArrayList<>();
    private int selected;
    /** Which of the selected starter's colours is shown. */
    private int colour;
    private @Nullable Button previousColour, nextColour;
    private boolean confirming;
    private @Nullable EditBox name;
    private @Nullable Button claim;
    private final List<Button> speciesButtons = new ArrayList<>();

    public StarterScreen() {
        super(Component.translatable("starterpets.starter.title"));
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    @Override
    protected void init() {
        starters.clear();
        starters.addAll(SpeciesRegistry.client().starters());
        speciesButtons.clear();
        int x = left(), y = top();
        for (int i = 0; i < starters.size(); i++) {
            int index = i;
            speciesButtons.add(addRenderableWidget(Button.builder(Component.translatable(CompanionSpecies.nameKey(starters.get(i))), b -> select(index))
                    .bounds(x + 6, y + 20 + i * 19, LIST_W - 6, 18).build()));
        }
        String oldName = name != null ? name.getValue() : "";
        name = new EditBox(font, x + LIST_W + 8, y + HEIGHT - 24, 140, 18, Component.translatable("starterpets.starter.name"));
        name.setMaxLength(com.jax3.starterpets.companion.Companions.MAX_NAME);
        name.setValue(oldName);
        name.setHint(Component.translatable("starterpets.starter.name_hint").withStyle(ChatFormatting.DARK_GRAY));
        addRenderableWidget(name);
        claim = addRenderableWidget(Button.builder(Component.empty(), b -> claim()).bounds(x + WIDTH - 136, y + HEIGHT - 25, 130, 20).build());
        int px = x + LIST_W + 8;
        previousColour = addRenderableWidget(Button.builder(Component.literal("<"), b -> selectColour(colour - 1))
                .bounds(px + 2, y + COLOUR_Y, 14, 14).build());
        nextColour = addRenderableWidget(Button.builder(Component.literal(">"), b -> selectColour(colour + 1))
                .bounds(px + PREVIEW_W - 16, y + COLOUR_Y, 14, 14).build());
        updateButtons();
    }

    /** Shows the starter at {@code index} (also used by the dev screen check). */
    public void select(int index) {
        selected = index;
        colour = 0;
        confirming = false;
        updateButtons();
    }

    /** Shows the selected starter's colour at {@code index}, wrapping round (also used by the dev screen check). */
    public void selectColour(int index) {
        int count = colours().size();
        colour = count == 0 ? 0 : Math.floorMod(index, count);
        confirming = false;
        updateButtons();
    }

    private List<String> colours() {
        if (starters.isEmpty()) return List.of();
        return SpeciesRegistry.client().get(starters.get(selected)).map(CompanionSpecies::colourValues).orElse(List.of());
    }

    /** The colour shown, or empty for a starter that comes in one. */
    private String colourValue() {
        List<String> values = colours();
        return values.isEmpty() ? "" : values.get(Math.min(colour, values.size() - 1));
    }

    private void updateButtons() {
        for (int i = 0; i < speciesButtons.size(); i++) speciesButtons.get(i).active = i != selected;
        boolean coloured = colours().size() > 1;
        if (previousColour != null) previousColour.visible = coloured;
        if (nextColour != null) nextColour.visible = coloured;
        if (claim != null) {
            claim.active = !starters.isEmpty();
            claim.setMessage(confirming ? Component.translatable("starterpets.starter.confirm").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("starterpets.starter.claim"));
        }
    }

    private void claim() {
        if (starters.isEmpty()) return;
        if (!confirming) {
            confirming = true;
            updateButtons();
            return;
        }
        ClientPacketDistributor.sendToServer(new ClaimStarterPayload(starters.get(selected), name != null ? name.getValue() : "", colourValue()));
        onClose();
    }

    @Override
    public void tick() {
        super.tick();
        UiParts.tickPreviews();
        if (starters.isEmpty() && !SpeciesRegistry.client().starters().isEmpty()) rebuildWidgets();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = left(), y = top();
        UiParts.panel(g, x, y, WIDTH, HEIGHT);
        UiParts.inset(g, x + 4, y + 16, LIST_W, HEIGHT - 20);
        UiParts.inset(g, x + LIST_W + 8, y + 16, PREVIEW_W, 112);
        UiParts.inset(g, x + LIST_W + PREVIEW_W + 12, y + 16, WIDTH - LIST_W - PREVIEW_W - 16, HEIGHT - 46);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x = left(), y = top();
        g.text(font, title, x + 6, y + 5, UiParts.GOLD, false);
        if (starters.isEmpty()) {
            g.text(font, Component.translatable("starterpets.starter.loading"), x + LIST_W + 12, y + 24, UiParts.MUTED, false);
            return;
        }
        Identifier id = starters.get(selected);
        CompanionSpecies species = SpeciesRegistry.client().get(id).orElse(null);
        if (species == null) return;
        // The preview, its name and speciality under it.
        int px = x + LIST_W + 8;
        LivingEntity preview = UiParts.preview(species, colourValue());
        String shown = colourValue();
        if (preview != null) UiParts.entity(g, preview, px, y + 18, px + PREVIEW_W, y + (shown.isEmpty() ? 126 : COLOUR_Y), a);
        if (!shown.isEmpty()) {
            Component colourName = Component.translatable(CompanionSpecies.colourKey(id, shown));
            int count = colours().size();
            if (count > 1) colourName = colourName.copy().append(Component.literal(" " + (colour + 1) + "/" + count).withStyle(ChatFormatting.DARK_GRAY));
            g.text(font, colourName, px + (PREVIEW_W - font.width(colourName)) / 2, y + COLOUR_Y + 3, UiParts.TEXT, false);
        }
        Component speciesName = Component.translatable(CompanionSpecies.nameKey(id)).withStyle(ChatFormatting.BOLD);
        g.text(font, speciesName, px + (PREVIEW_W - font.width(speciesName)) / 2, y + 132, UiParts.GOLD, false);
        Component speciality = Component.translatable("starterpets.speciality." + species.speciality());
        UiParts.wrapped(g, font, speciality, px + 2, y + 144, PREVIEW_W - 4, UiParts.MUTED);
        // Ratings.
        int rx = x + LIST_W + PREVIEW_W + 16;
        int ry = y + 20;
        CompanionSpecies.Ratings r = species.ratings();
        String[] labels = {"combat", "defence", "mobility", "support", "utility"};
        int[] values = {r.combat(), r.defence(), r.mobility(), r.support(), r.utility()};
        int[] colours = {0xFFE0605A, 0xFF6A9CE0, 0xFF6AD0A0, 0xFFE0A0E0, 0xFFE0C060};
        int labelW = 0;
        for (String label : labels) labelW = Math.max(labelW, font.width(Component.translatable("starterpets.rating." + label)));
        for (int i = 0; i < 5; i++) {
            int ly = ry + i * 10;
            g.text(font, Component.translatable("starterpets.rating." + labels[i]), rx, ly, UiParts.TEXT, false);
            UiParts.stars(g, rx + labelW + 6, ly + 1, values[i], colours[i]);
        }
        // Abilities.
        int textW = WIDTH - LIST_W - PREVIEW_W - 24;
        int ty = ry + 54;
        for (Ability passive : species.passives()) {
            ty = ability(g, passive, Component.translatable("starterpets.ability.passive"), rx, ty, textW);
        }
        if (species.active().isPresent()) {
            MutableComponent kind = Component.translatable("starterpets.ability.active_cooldown", species.cooldown());
            ty = ability(g, species.active().get(), kind, rx, ty, textW);
        }
        // Evolution paths.
        if (!species.evolutions().isEmpty() && ty < y + HEIGHT - 66) {
            g.text(font, Component.translatable("starterpets.starter.evolutions"), rx, ty + 2, UiParts.GOLD, false);
            ty += 12;
            for (List<String> path : species.evolutions()) {
                MutableComponent line = Component.translatable(CompanionSpecies.nameKey(id));
                for (String stage : path) line.append(" → ").append(Component.translatable(CompanionSpecies.evolutionKey(stage)));
                ty = UiParts.wrapped(g, font, line, rx + 4, ty, textW - 4, UiParts.TEXT);
            }
        }
        g.text(font, Component.translatable("starterpets.starter.once").withStyle(ChatFormatting.ITALIC),
                rx, y + HEIGHT - 42, UiParts.MUTED, false);
    }

    private int ability(GuiGraphicsExtractor g, Ability ability, Component kind, int x, int y, int width) {
        g.text(font, Component.translatable(ability.name()).withStyle(ChatFormatting.BOLD).append(" ")
                .append(kind.copy().withStyle(ChatFormatting.DARK_GRAY)), x, y, UiParts.GOLD, false);
        return UiParts.wrapped(g, font, Component.translatable(ability.name() + ".desc"), x + 4, y + 10, width - 4, UiParts.TEXT) + 3;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
