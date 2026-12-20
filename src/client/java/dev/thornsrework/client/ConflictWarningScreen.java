package dev.thornsrework.client;

import dev.thornsrework.ConflictWarningPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Gentle in-game notice shown when another mod or data pack also provides minecraft:thorns.
 * The world stays visible behind the panel and gameplay resumes as soon as the player continues.
 */
public final class ConflictWarningScreen extends Screen {
    private static final int PANEL_BACKGROUND = 0xE6161412;
    private static final int PANEL_BORDER = 0xFFE0A94A;
    private static final int TITLE_COLOR = 0xFFFFD37A;
    private static final int SUBTITLE_COLOR = 0xFFB8B2A6;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int PADDING = 16;
    private static final int LINE_HEIGHT = 10;
    private static final int PARAGRAPH_GAP = 6;
    private static final int BUTTON_HEIGHT = 20;

    private final ConflictWarningPayload payload;
    private final List<WrappedParagraph> paragraphs = new ArrayList<>();
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;

    public ConflictWarningScreen(ConflictWarningPayload payload) {
        super(Text.literal("Thorns Rework · 模组冲突警告"));
        this.payload = payload;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(400, Math.max(220, width - 24));
        int contentWidth = panelWidth - PADDING * 2;

        paragraphs.clear();
        int bodyHeight = 0;
        for (Text paragraph : bodyTexts()) {
            List<OrderedText> lines = textRenderer.wrapLines(paragraph, contentWidth);
            paragraphs.add(new WrappedParagraph(lines));
            bodyHeight += lines.size() * LINE_HEIGHT + PARAGRAPH_GAP;
        }

        int headerHeight = LINE_HEIGHT + 2 + LINE_HEIGHT + 10;
        panelHeight = PADDING + headerHeight + bodyHeight + 12 + BUTTON_HEIGHT + 14;
        panelX = (width - panelWidth) / 2;
        panelY = Math.max(8, (height - panelHeight) / 2);

        int buttonY = panelY + panelHeight - 14 - BUTTON_HEIGHT;
        int gap = 8;
        int buttonWidth = (contentWidth - gap) / 2;
        int buttonsLeft = panelX + (panelWidth - (buttonWidth * 2 + gap)) / 2;

        addDrawableChild(ButtonWidget.builder(Text.literal("继续游戏 (Continue)"), button -> close())
                .dimensions(buttonsLeft, buttonY, buttonWidth, BUTTON_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("复制详情 (Copy)"), button -> {
            if (client != null) {
                client.keyboard.setClipboard(details());
            }
            button.setMessage(Text.literal("已复制 (Copied)"));
        }).dimensions(buttonsLeft + buttonWidth + gap, buttonY, buttonWidth, BUTTON_HEIGHT).build());
    }

    private List<Text> bodyTexts() {
        List<Text> lines = new ArrayList<>();
        lines.add(Text.literal("检测到其他模组或数据包也提供了 minecraft:thorns（荆棘）附魔定义，与 Thorns Rework 冲突。"));
        lines.add(labelled("冲突来源：", String.join(", ", payload.conflicts())));
        lines.add(labelled("当前生效：", payload.active()));
        if (!payload.providers().isEmpty()) {
            lines.add(Text.literal("所有来源：" + String.join(", ", payload.providers()))
                    .formatted(Formatting.GRAY));
        }
        lines.add(Text.literal("你可以继续游戏，但荆棘附魔可能不会完全按 Thorns Rework 的规则生效。要恢复完整效果，请移除冲突的模组或数据包后重启。"));
        lines.add(Text.literal("Another mod or data pack also provides minecraft:thorns. You can keep playing, but Thorns Rework may be overridden. Remove the conflicting mod or pack and restart to restore full behavior.")
                .formatted(Formatting.GRAY));
        return lines;
    }

    private static Text labelled(String label, String value) {
        return Text.literal(label).formatted(Formatting.GOLD)
                .append(Text.literal(value).formatted(Formatting.WHITE));
    }

    private String details() {
        return "Thorns Rework conflict for minecraft:thorns\n"
                + "Conflicting packs/mods: " + String.join(", ", payload.conflicts()) + "\n"
                + "Providers: " + String.join(", ", payload.providers()) + "\n"
                + "Active provider: " + payload.active();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Background and panel are drawn in render() so widgets stay above the panel.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderInGameBackground(context);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_BACKGROUND);
        context.drawBorder(panelX, panelY, panelWidth, panelHeight, PANEL_BORDER);

        int centerX = panelX + panelWidth / 2;
        int y = panelY + PADDING;
        context.drawCenteredTextWithShadow(textRenderer, title, centerX, y, TITLE_COLOR);
        y += LINE_HEIGHT + 2;
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Mod conflict warning"), centerX, y,
                SUBTITLE_COLOR);
        y += LINE_HEIGHT + 10;
        for (WrappedParagraph paragraph : paragraphs) {
            for (OrderedText line : paragraph.lines()) {
                context.drawTextWithShadow(textRenderer, line, panelX + PADDING, y, TEXT_COLOR);
                y += LINE_HEIGHT;
            }
            y += PARAGRAPH_GAP;
        }
        super.render(context, mouseX, mouseY, delta);
    }

    private record WrappedParagraph(List<OrderedText> lines) {
    }
}
