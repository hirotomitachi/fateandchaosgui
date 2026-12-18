package pl.fatechaos.gui.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;
import pl.fatechaos.gui.logic.MerchantMenu;
import pl.fatechaos.gui.logic.Money;
import pl.fatechaos.gui.net.Net;
import pl.fatechaos.gui.net.Snapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * GUI kupca. Układ wzorowany na wireframe: nagłówek (nazwa / typ / stopień), zakładki,
 * lista po lewej (przewijana tylko gdy się nie mieści), panel szczegółów po prawej,
 * cena nad przyciskiem ZAPŁAĆ (zielona = stać gracza, czerwona = nie stać).
 * Wszystkie dane pochodzą z migawek wysyłanych przez serwer.
 */
public class MerchantScreen extends AbstractContainerScreen<MerchantMenu> {

    // --- geometria (współrzędne względem lewego górnego rogu okna)
    private static final int W = 352, H = 196;
    private static final int TAB_X = 8, TAB_Y = 22, TAB_W = 112, TAB_H = 18;
    private static final int LIST_X = 8, LIST_Y = 46, LIST_W = 120, ROW_H = 20, LIST_VIS = 7, SB_W = 6;
    private static final int RP_X = 142, RP_W = 202, CX = RP_X + RP_W / 2;
    private static final int REQ_Y = 58, REQ_W = 126, REQ_ROW = 18, REQ_VIS = 5;
    private static final int PAY_W = 92, PAY_H = 18, PAY_X = W - 8 - PAY_W, PAY_Y = 174;

    // --- kolory
    private static final int TEXT = 0xFF303030, WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF00A000, RED = 0xFFFF5555, GRAY = 0xFF6A6A6A, BLACK = 0xFF000000;

    /**
     * Tekstury GUI - każdy element ma własny plik PNG w assets/fatechaosgui/textures/gui/
     * (nazwa pliku = nazwa z enuma małymi literami, np. TAB_CRAFT_IDLE -> tab_craft_idle.png),
     * więc w resourcepacku można zmienić każdą część osobno. Tekstura jest rozciągana na cały element,
     * więc może mieć dowolną rozdzielczość (domyślnie: rozmiar elementu w pikselach GUI, podany niżej)
     * - ważne tylko, by zachować proporcje. Ikony (check/cross) są rysowane 1:1.
     */
    private enum Tex {
        BACKGROUND(352, 196),           // uniwersalne tło całego okna
        BACKGROUND_CRAFT(352, 196),     // nakładka tylko na zakładce Wytwórz (domyślnie przezroczysta)
        BACKGROUND_BUY(352, 196),       // nakładka tylko na zakładce Kup (domyślnie przezroczysta)
        BACKGROUND_REPAIR(352, 196),    // nakładka tylko na zakładce Napraw (domyślnie przezroczysta)
        HEADER_NAME(112, 14),
        HEADER_TYPE(112, 14),
        HEADER_TIER(112, 14),
        TAB_CRAFT_IDLE(112, 18),
        TAB_CRAFT_HOVER(112, 18),
        TAB_CRAFT_ACTIVE(112, 18),
        TAB_BUY_IDLE(112, 18),
        TAB_BUY_HOVER(112, 18),
        TAB_BUY_ACTIVE(112, 18),
        TAB_REPAIR_IDLE(112, 18),
        TAB_REPAIR_HOVER(112, 18),
        TAB_REPAIR_ACTIVE(112, 18),
        LIST_BG(112, 140),
        ROW_IDLE(110, 20),              // domyślnie przezroczysty
        ROW_HOVER(110, 20),
        ROW_SELECTED(110, 20),
        REQ_BG(118, 90),
        PREVIEW_CRAFT(62, 62),
        PREVIEW_BUY(52, 52),
        PREVIEW_REPAIR(62, 62),
        QTY_IDLE(28, 16),
        QTY_HOVER(28, 16),
        QTY_ACTIVE(28, 16),
        PAY_ENABLED(92, 18),
        PAY_HOVER(92, 18),
        PAY_DISABLED(92, 18),
        SCROLL_TRACK(6, 140),
        SCROLL_THUMB(6, 24),
        BAR_FRAME(122, 8),
        TOAST(120, 14),                 // tło komunikatu pod oknem (rozciągane do szerokości tekstu)
        ICON_CHECK(14, 12),
        ICON_CROSS(10, 10);

        final int w, h;
        final ResourceLocation rl;

        Tex(int w, int h) {
            this.w = w;
            this.h = h;
            this.rl = new ResourceLocation("fatechaosgui", "textures/gui/" + name().toLowerCase() + ".png");
        }
    }

    private static final Tex[] HEADERS = {Tex.HEADER_NAME, Tex.HEADER_TYPE, Tex.HEADER_TIER};
    private static final Tex[][] TABS = {
            {Tex.TAB_CRAFT_IDLE, Tex.TAB_CRAFT_HOVER, Tex.TAB_CRAFT_ACTIVE},
            {Tex.TAB_BUY_IDLE, Tex.TAB_BUY_HOVER, Tex.TAB_BUY_ACTIVE},
            {Tex.TAB_REPAIR_IDLE, Tex.TAB_REPAIR_HOVER, Tex.TAB_REPAIR_ACTIVE}
    };
    private static final Tex[] TAB_BACKGROUNDS = {Tex.BACKGROUND_CRAFT, Tex.BACKGROUND_BUY, Tex.BACKGROUND_REPAIR};
    private static final String[] TAB_KEYS = {"craft", "buy", "repair"};

    // --- stan
    private int tab = 0;
    private boolean opening = true;   // czekamy na pierwszą migawkę po wejściu w zakładkę
    private boolean waiting = false;  // wysłano ZAPŁAĆ, czekamy na odpowiedź
    private Snapshot snap;
    private int seenVersion = -1;
    private int selected = 0;
    private int qtyIdx = 0;
    private final Scroller listScroll = new Scroller(LIST_VIS);
    private final Scroller reqScroll = new Scroller(REQ_VIS);
    private Scroller dragging;

    private Component feedback;
    private boolean feedbackOk;
    private long feedbackUntil;

    // tooltip ustawiany podczas rysowania, rysowany na końcu
    private ItemStack tipItem = ItemStack.EMPTY;
    private List<Component> tipLines;

    public MerchantScreen(MerchantMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = W;
        this.imageHeight = H;
    }

    // NOWE: sprawdzenie, czy dana zakładka jest dostępna
    private boolean isTabEnabled(int i) {
        if (snap == null) return true;
        return switch (i) {
            case 0 -> snap.craftEnabled;
            case 2 -> snap.repairEnabled;
            default -> true;
        };
    }

    // ================================================================= stan / migawki

    private boolean ready() {
        return snap != null && snap.tab == tab;
    }

    private List<Snapshot.Entry> entries() {
        return ready() ? snap.entries : List.of();
    }

    private Snapshot.Entry sel() {
        List<Snapshot.Entry> es = entries();
        return selected >= 0 && selected < es.size() ? es.get(selected) : null;
    }

    private void syncSnapshot() {
        if (menu.getVersion() == seenVersion) return;
        seenVersion = menu.getVersion();
        Snapshot s = menu.getSnapshot();
        if (s == null || s.tab != tab) return; // spóźniona odpowiedź na inną zakładkę

        snap = s;
        waiting = false;

        // NOWE: jeśli bieżąca zakładka jest wyłączona, przełącz na pierwszą dostępną
        if (!isTabEnabled(s.tab)) {
            for (int i = 0; i < 3; i++) {
                if (isTabEnabled(i)) {
                    switchTab(i);
                    return;
                }
            }
        }

        int n = s.entries.size();

        if (opening) { // zawsze zaczynamy od pierwszej pozycji i najmniejszej ilości
            selected = 0;
            qtyIdx = 0;
            listScroll.offset = 0;
            opening = false;
        } else if (s.selectId >= 0) {
            int idx = -1;
            for (int i = 0; i < n; i++) if (s.entries.get(i).id == s.selectId) idx = i;
            selected = idx >= 0 ? idx : Math.min(selected, Math.max(0, n - 1));
        } else {
            selected = Math.min(selected, Math.max(0, n - 1));
        }

        reqScroll.offset = 0;
        listScroll.total = n;
        listScroll.ensureVisible(selected);
        clampQty();

        if (s.feedback != null) {
            feedback = s.feedback;
            feedbackOk = s.feedbackOk;
            feedbackUntil = System.currentTimeMillis() + 5000;
        }
    }

    private void clampQty() {
        Snapshot.Entry e = sel();
        if (e == null) { qtyIdx = 0; return; }
        qtyIdx = Math.max(0, Math.min(qtyIdx, e.packs.length - 1));
    }

    private void switchTab(int t) {
        if (t == tab) return;
        tab = t;
        opening = true;
        waiting = false;
        selected = 0;
        qtyIdx = 0;
        Net.CHANNEL.sendToServer(new Net.RequestTabC2S(menu.containerId, t));
    }

    private void select(int i) {
        if (i == selected || i < 0 || i >= entries().size()) return;
        selected = i;
        qtyIdx = 0;
        reqScroll.offset = 0;
        listScroll.ensureVisible(i);
    }

    private int qty(Snapshot.Entry e) {
        return tab == 1 ? e.packs[Math.max(0, Math.min(qtyIdx, e.packs.length - 1))] : 1;
    }

    private long totalPrice(Snapshot.Entry e) {
        return tab == 1 ? e.price * qty(e) : e.price;
    }

    /** null = można płacić, inaczej powód blokady. */
    private Component payBlock() {
        Snapshot.Entry e = sel();
        if (!ready() || e == null) return Component.translatable("fatechaosgui.gui.none_selected");
        if (waiting) return Component.translatable("fatechaosgui.gui.waiting");
        if (e.locked) return e.lockNote;
        if (tab == 0 && !e.ready) return Component.translatable("fatechaosgui.gui.need_materials");
        if (snap.balance < totalPrice(e)) return Component.translatable("fatechaosgui.gui.no_money");
        return null;
    }

    private void pay() {
        Snapshot.Entry e = sel();
        if (e == null || payBlock() != null) return;
        waiting = true;
        Net.CHANNEL.sendToServer(new Net.ConfirmC2S(
                menu.containerId, tab, e.id, qty(e), e.damage,
                ForgeRegistries.ITEMS.getKey(e.stack.getItem())
        ));
    }

    private String money(long cents) {
        return Money.format(cents, snap == null ? "$" : snap.currency);
    }

    // ================================================================= rysowanie

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        syncSnapshot();
        tipItem = ItemStack.EMPTY;
        tipLines = null;
        renderBackground(g);
        tex(g, Tex.BACKGROUND, leftPos, topPos, W, H);
        tex(g, TAB_BACKGROUNDS[tab], leftPos, topPos, W, H);
        drawHeader(g);
        drawTabs(g, mx, my);
        drawList(g, mx, my);

        Snapshot.Entry e = sel();
        if (!ready()) {
            centered(g, Component.translatable("fatechaosgui.gui.loading").getString(), ax(CX), ay(100), GRAY);
        } else if (e == null) {
            String key = (tab == 2 && !snap.repairEnabled)
                    ? "fatechaosgui.gui.repair_disabled"
                    : tab == 2 ? "fatechaosgui.gui.nothing_to_repair" : "fatechaosgui.gui.empty";
            centered(g, Component.translatable(key).getString(), ax(CX), ay(100), BLACK);
        } else {
            switch (tab) {
                case 0 -> drawCraft(g, mx, my, e);
                case 1 -> drawBuy(g, mx, my, e);
                default -> drawRepair(g, mx, my, e);
            }
        }
        drawBottom(g, mx, my, e);
        drawFeedback(g);

        if (tipLines != null) {
            g.renderComponentTooltip(font, tipLines, mx, my);
        } else if (!tipItem.isEmpty()) {
            g.renderComponentTooltip(font, getTooltipFromItem(minecraft, tipItem), mx, my);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        // całość rysowana w render()
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        // brak standardowych etykiet
    }

    private void drawHeader(GuiGraphics g) {
        String name = snap != null && !snap.merchantName.isEmpty() ? snap.merchantName : title.getString();
        Component type = snap != null ? snap.typeLabel : Component.empty();
        Component tier = snap != null ? snap.tierLabel : Component.empty();
        String[] labels = {name, type.getString(), tier.getString()};
        for (int i = 0; i < 3; i++) {
            int x = TAB_X + i * TAB_W;
            tex(g, HEADERS[i], ax(x), ay(6), TAB_W, 14);
            marqueeCentered(g, labels[i], ax(x + TAB_W / 2), ay(9), TAB_W - 8, i == 0 ? WHITE : 0xFFEFEFEF);
        }
    }

    private void drawTabs(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < 3; i++) {
            if (!isTabEnabled(i)) continue; // NOWE: pomiń wyłączone zakładki
            int x = TAB_X + i * TAB_W;
            boolean active = i == tab;
            boolean hover = in(mx, my, x, TAB_Y, TAB_W, TAB_H);
            tex(g, TABS[i][active ? 2 : hover ? 1 : 0], ax(x), ay(TAB_Y), TAB_W, TAB_H);
            String label = Component.translatable("fatechaosgui.tab." + TAB_KEYS[i]).getString().toUpperCase();
            centered(g, label, ax(x + TAB_W / 2), ay(TAB_Y + 5), WHITE);
        }
    }

    private void drawList(GuiGraphics g, int mx, int my) {
        List<Snapshot.Entry> es = entries();
        int bodyW = LIST_W - SB_W - 2;
        tex(g, Tex.LIST_BG, ax(LIST_X), ay(LIST_Y), bodyW, ROW_H * LIST_VIS);
        listScroll.total = es.size();
        listScroll.x = ax(LIST_X + LIST_W - SB_W);
        listScroll.y = ay(LIST_Y);
        listScroll.h = ROW_H * LIST_VIS;
        listScroll.clamp();

        for (int r = 0; r < LIST_VIS; r++) {
            int i = listScroll.offset + r;
            if (i >= es.size()) break;
            Snapshot.Entry e = es.get(i);
            int rx = LIST_X + 1, ry = LIST_Y + r * ROW_H, rw = bodyW - 2;
            boolean isSel = i == selected;
            boolean hover = in(mx, my, rx, ry, rw, ROW_H);
            tex(g, isSel ? Tex.ROW_SELECTED : hover ? Tex.ROW_HOVER : Tex.ROW_IDLE, ax(rx), ay(ry), rw, ROW_H);
            g.renderItem(e.stack, ax(rx + 2), ay(ry + 2));
            g.renderItemDecorations(font, e.stack, ax(rx + 2), ay(ry + 2));

            // wskaźnik z prawej: ✓/✕ (wytwórz), cena lub ✕ (kup), % zużycia (napraw)
            int indW = 0;
            int textColor = isSel ? WHITE : (e.locked ? GRAY : 0xFF202020);
            if (tab == 0) {
                boolean good = e.ready && !e.locked;
                indW = good ? 14 : 10;
                if (good) icon(g, Tex.ICON_CHECK, ax(rx + rw - indW - 2), ay(ry + 4));
                else icon(g, Tex.ICON_CROSS, ax(rx + rw - indW - 2), ay(ry + 5));
            } else if (tab == 1) {
                if (e.locked) {
                    indW = 10;
                    icon(g, Tex.ICON_CROSS, ax(rx + rw - indW - 2), ay(ry + 5));
                } else {
                    String p = money(e.price);
                    indW = font.width(p);
                    str(g, p, ax(rx + rw - indW - 3), ay(ry + 6), isSel ? 0xFFE0E0E0 : 0xFF404040);
                }
            } else {
                int pct = e.maxDamage <= 0 ? 0 : Math.round(100f * (e.maxDamage - e.damage) / e.maxDamage);
                String p = pct + "%";
                indW = font.width(p);
                str(g, p, ax(rx + rw - indW - 3), ay(ry + 6), isSel ? WHITE : 0xFF404040);
            }

            int nameW = rw - 22 - indW - 6;
            marquee(g, e.stack.getHoverName().getString(), ax(rx + 22), ay(ry + 6), Math.max(10, nameW), textColor);

            if (hover) {
                List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, e.stack));
                if (e.locked) lines.add(e.lockNote.copy().withStyle(net.minecraft.ChatFormatting.RED));
                tipLines = lines;
            }
        }
        listScroll.draw(g);
    }

    // ----------------------------------------------------------------- zakładka: wytwórz

    private void drawCraft(GuiGraphics g, int mx, int my, Snapshot.Entry e) {
        str(g, Component.translatable("fatechaosgui.gui.ingredients").getString(), ax(RP_X), ay(46), WHITE);
        int bodyW = REQ_W - SB_W - 2;
        tex(g, Tex.REQ_BG, ax(RP_X), ay(REQ_Y), bodyW, REQ_ROW * REQ_VIS);
        reqScroll.total = e.reqs.size();
        reqScroll.x = ax(RP_X + REQ_W - SB_W);
        reqScroll.y = ay(REQ_Y);
        reqScroll.h = REQ_ROW * REQ_VIS;
        reqScroll.clamp();

        for (int r = 0; r < REQ_VIS; r++) {
            int i = reqScroll.offset + r;
            if (i >= e.reqs.size()) break;
            Snapshot.Req q = e.reqs.get(i);
            int ry = REQ_Y + r * REQ_ROW;
            g.renderItem(q.icon, ax(RP_X + 2), ay(ry + 1));
            String cnt = q.owned + "/" + q.needed;
            int cw = font.width(cnt);
            boolean ok = q.ok();
            int right = RP_X + bodyW - 3;
            if (ok) icon(g, Tex.ICON_CHECK, ax(right - 14), ay(ry + 3));
            else icon(g, Tex.ICON_CROSS, ax(right - 12), ay(ry + 4));
            str(g, cnt, ax(right - 18 - cw), ay(ry + 5), ok ? 0xFF204020 : RED);

            int labelW = bodyW - 22 - cw - 24;
            marquee(g, q.label.getString(), ax(RP_X + 22), ay(ry + 5), Math.max(10, labelW), 0xFF202020);

            if (in(mx, my, RP_X, ry, bodyW, REQ_ROW)) {
                List<Component> lines = new ArrayList<>();
                lines.add(q.label);
                if (!q.schematic) {
                    lines.add(Component.translatable("fatechaosgui.gui.owned", q.owned, q.needed)
                            .withStyle(ok ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
                } else {
                    lines.add(Component.translatable(ok ? "fatechaosgui.gui.schematic_known" : "fatechaosgui.gui.schematic_missing")
                            .withStyle(ok ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
                }
                tipLines = lines;
            }
        }
        reqScroll.draw(g);

        // podgląd wytwarzanego przedmiotu
        drawPreview(g, mx, my, e.stack, Tex.PREVIEW_CRAFT, 282, 46, 62, 3);
        if (e.stack.getCount() > 1) {
            centered(g, "x" + e.stack.getCount(), ax(313), ay(112), TEXT);
        }
        if (e.locked) {
            marquee(g, e.lockNote.getString(), ax(RP_X), ay(150), RP_W, RED);
        }
    }

    // ----------------------------------------------------------------- zakładka: kup

    private void drawBuy(GuiGraphics g, int mx, int my, Snapshot.Entry e) {
        marqueeCentered(g, e.stack.getHoverName().getString(), ax(CX), ay(48), RP_W, WHITE);
        centered(g, Component.translatable("fatechaosgui.gui.quantity").getString(), ax(CX), ay(60), WHITE);
        int n = e.packs.length;
        int bw = 28, gap = 4;
        int total = n * bw + (n - 1) * gap;
        int x0 = CX - total / 2;
        for (int i = 0; i < n; i++) {
            int bx = x0 + i * (bw + gap);
            boolean active = i == qtyIdx;
            boolean hover = in(mx, my, bx, 70, bw, 16);
            tex(g, active ? Tex.QTY_ACTIVE : hover ? Tex.QTY_HOVER : Tex.QTY_IDLE, ax(bx), ay(70), bw, 16);
            centered(g, Integer.toString(e.packs[i]), ax(bx + bw / 2), ay(74), active ? WHITE : 0xFF1A1A1A);
        }
        drawPreview(g, mx, my, e.stack, Tex.PREVIEW_BUY, CX - 26, 94, 52, 2);
        if (e.locked) {
            marqueeCentered(g, e.lockNote.getString(), ax(CX), ay(150), RP_W, RED);
        } else {
            centered(g, "x" + (e.stack.getCount() * qty(e)), ax(CX), ay(150), TEXT);
        }
    }

    // ----------------------------------------------------------------- zakładka: napraw

    private void drawRepair(GuiGraphics g, int mx, int my, Snapshot.Entry e) {
        drawPreview(g, mx, my, e.stack, Tex.PREVIEW_REPAIR, CX - 31, 48, 62, 3);
        String name = e.stack.getHoverName().getString();
        if (!e.note.getString().isEmpty()) name += " (" + e.note.getString() + ")";
        marqueeCentered(g, name, ax(CX), ay(114), RP_W, WHITE);
        int left = Math.max(0, e.maxDamage - e.damage);
        centered(g, Component.translatable("fatechaosgui.gui.durability", left, e.maxDamage).getString(),
                ax(CX), ay(126), WHITE);
        float frac = e.maxDamage <= 0 ? 0f : Mth.clamp(left / (float) e.maxDamage, 0f, 1f);
        int bx = CX - 60;
        tex(g, Tex.BAR_FRAME, ax(bx - 1), ay(137), 122, 8);
        g.fill(ax(bx), ay(138), ax(bx + Math.round(120 * frac)), ay(144),
                0xFF000000 | Mth.hsvToRgb(frac / 3.0F, 1.0F, 1.0F));
        // dopłata za zły typ kupca jest pokazana jako czerwone "xN" obok ceny (patrz drawBottom)
    }

    // ----------------------------------------------------------------- dół: saldo, cena, ZAPŁAĆ

    private void drawBottom(GuiGraphics g, int mx, int my, Snapshot.Entry e) {
        if (snap != null) {
            str(g, Component.translatable("fatechaosgui.gui.balance").getString(), ax(RP_X), ay(166), WHITE);
            str(g, money(snap.balance), ax(RP_X), ay(177), WHITE);
        }
        int payCx = PAY_X + PAY_W / 2;
        if (ready() && e != null) {
            long price = totalPrice(e);
            boolean afford = snap.balance >= price;
            String ps = money(price);
            boolean surcharge = tab == 2 && e.wrongType;
            String xs = surcharge ? "x" + fmtMult(e.wrongMult) : "";
            int pw = font.width(ps), xw = surcharge ? font.width(xs) : 0, gap = surcharge ? 3 : 0;
            int sx = ax(payCx) - (pw + gap + xw) / 2;
            str(g, ps, sx, ay(162), afford ? GREEN : RED);
            if (surcharge) {
                int xx = sx + pw + gap;
                str(g, xs, xx, ay(162), RED);
                if (tipLines == null && in(mx, my, xx - leftPos, 162, xw, font.lineHeight)) {
                    tipLines = List.of(Component.translatable("fatechaosgui.gui.wrong_type"));
                }
            }
        }
        Component block = payBlock();
        boolean enabled = block == null;
        boolean hover = in(mx, my, PAY_X, PAY_Y, PAY_W, PAY_H);
        tex(g, !enabled ? Tex.PAY_DISABLED : hover ? Tex.PAY_HOVER : Tex.PAY_ENABLED,
                ax(PAY_X), ay(PAY_Y), PAY_W, PAY_H);
        centered(g, Component.translatable("fatechaosgui.gui.pay").getString().toUpperCase(),
                ax(payCx), ay(PAY_Y + 5), enabled ? WHITE : 0xFF606060);
        if (hover && !enabled && block != null && tipLines == null) {
            tipLines = List.of(block);
        }
    }

    private void drawFeedback(GuiGraphics g) {
        if (feedback == null || System.currentTimeMillis() > feedbackUntil) return;
        String s = font.plainSubstrByWidth(feedback.getString(), W);
        int w = font.width(s) + 12;
        int x = leftPos + (W - w) / 2, y = topPos + H + 6;
        tex(g, Tex.TOAST, x, y, w, 14);
        g.drawString(font, s, x + 6, y + 3, feedbackOk ? 0xFF55FF55 : 0xFFFF5555, false);
    }

    private void drawPreview(GuiGraphics g, int mx, int my, ItemStack stack, Tex bg,
                             int x, int y, int size, int scale) {
        tex(g, bg, ax(x), ay(y), size, size);
        int off = (size - 16 * scale) / 2;
        g.pose().pushPose();
        g.pose().translate(ax(x) + off, ay(y) + off, 0);
        g.pose().scale(scale, scale, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
        if (in(mx, my, x, y, size, size) && tipLines == null) tipItem = stack;
    }

    // ================================================================= wejście

    @Override
    public boolean mouseClicked(double dmx, double dmy, int button) {
        if (button != 0) return super.mouseClicked(dmx, dmy, button);
        int mx = (int) dmx, my = (int) dmy;

        for (int i = 0; i < 3; i++) {
            if (!isTabEnabled(i)) continue; // NOWE: ignoruj kliknięcia w wyłączone zakładki
            if (in(mx, my, TAB_X + i * TAB_W, TAB_Y, TAB_W, TAB_H)) {
                if (i != tab) click();
                switchTab(i);
                return true;
            }
        }

        if (!ready()) return true;

        if (listScroll.overTrack(dmx, dmy)) {
            dragging = listScroll;
            listScroll.dragTo(dmy);
            return true;
        }
        if (tab == 0 && reqScroll.overTrack(dmx, dmy)) {
            dragging = reqScroll;
            reqScroll.dragTo(dmy);
            return true;
        }

        // wiersze listy
        for (int r = 0; r < LIST_VIS; r++) {
            int i = listScroll.offset + r;
            if (i >= entries().size()) break;
            if (in(mx, my, LIST_X + 1, LIST_Y + r * ROW_H, LIST_W - SB_W - 4, ROW_H)) {
                if (i != selected) click();
                select(i);
                return true;
            }
        }

        Snapshot.Entry e = sel();
        if (e != null && tab == 1) {
            int n = e.packs.length, bw = 28, gap = 4;
            int x0 = CX - (n * bw + (n - 1) * gap) / 2;
            for (int i = 0; i < n; i++) {
                if (in(mx, my, x0 + i * (bw + gap), 70, bw, 16)) {
                    if (i != qtyIdx) click();
                    qtyIdx = i;
                    return true;
                }
            }
        }

        if (in(mx, my, PAY_X, PAY_Y, PAY_W, PAY_H)) {
            if (payBlock() == null) {
                click();
                pay();
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null) {
            dragging.dragTo(my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double dmx, double dmy, double delta) {
        int mx = (int) dmx, my = (int) dmy;
        int step = delta > 0 ? -1 : 1;
        if (in(mx, my, LIST_X, LIST_Y, LIST_W, ROW_H * LIST_VIS)) {
            listScroll.scroll(step);
            return true;
        }
        if (tab == 0 && in(mx, my, RP_X, REQ_Y, REQ_W, REQ_ROW * REQ_VIS)) {
            reqScroll.scroll(step);
            return true;
        }
        return super.mouseScrolled(dmx, dmy, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ready()) {
            if (key == GLFW.GLFW_KEY_DOWN && selected + 1 < entries().size()) {
                select(selected + 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_UP && selected > 0) {
                select(selected - 1);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // ================================================================= narzędzia rysowania

    private int ax(int x) { return leftPos + x; }
    private int ay(int y) { return topPos + y; }

    /** Czy kursor (w pikselach ekranu) jest w prostokącie podanym we współrzędnych okna. */
    private boolean in(int mx, int my, int x, int y, int w, int h) {
        int lx = mx - leftPos, ly = my - topPos;
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    private void str(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(font, s, x, y, color, false);
    }

    private void centered(GuiGraphics g, String s, int cx, int y, int color) {
        g.drawString(font, s, cx - font.width(s) / 2, y, color, false);
    }

    private static String fmtMult(float m) {
        return m == Math.rint(m) ? Integer.toString((int) m) : Float.toString(m);
    }

    /** Rysuje ikonę 1:1 (z własnego pliku tekstury). */
    private static void icon(GuiGraphics g, Tex t, int x, int y) {
        tex(g, t, x, y, t.w, t.h);
    }

    /**
     * Rysuje CAŁĄ teksturę t rozciągniętą na prostokąt (w x h). Współrzędne UV 0..1 zamiast pikseli,
     * więc rozdzielczość pliku PNG nie ma znaczenia (resourcepack może dać np. 2x lub 4x większy obraz).
     */
    private static void tex(GuiGraphics g, Tex t, int x, int y, int w, int h) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(t.rl, x, y, w, h, 0f, 0f, 1, 1, 1, 1);
    }

    // ----------------------------------------------------------------- tekst przewijany (marquee)

    private static final int MARQUEE_PAUSE_MS = 900;
    private static final double MARQUEE_SPEED = 28.0; // px / s

    /**
     * Tekst w jednej linii: jeśli się mieści - zwykły, jeśli nie - przesuwa się tam i z powrotem
     * w oknie o szerokości w.
     */
    private void marquee(GuiGraphics g, String s, int x, int y, int w, int color) {
        int tw = font.width(s);
        if (tw <= w) {
            g.drawString(font, s, x, y, color, false);
            return;
        }
        int over = tw - w;
        long scrollMs = Math.max(1L, (long) (over / MARQUEE_SPEED * 1000.0));
        long cycle = 2L * (MARQUEE_PAUSE_MS + scrollMs);
        long c = System.currentTimeMillis() % cycle;
        double off;
        if (c < MARQUEE_PAUSE_MS) off = 0;
        else if (c < MARQUEE_PAUSE_MS + scrollMs) off = over * (double) (c - MARQUEE_PAUSE_MS) / scrollMs;
        else if (c < 2L * MARQUEE_PAUSE_MS + scrollMs) off = over;
        else off = over * (1.0 - (double) (c - 2L * MARQUEE_PAUSE_MS - scrollMs) / scrollMs);
        g.enableScissor(x, y - 1, x + w, y + font.lineHeight + 1);
        g.drawString(font, s, x - (int) Math.round(off), y, color, false);
        g.disableScissor();
    }

    private void marqueeCentered(GuiGraphics g, String s, int cx, int y, int w, int color) {
        int tw = font.width(s);
        if (tw <= w) {
            g.drawString(font, s, cx - tw / 2, y, color, false);
        } else {
            marquee(g, s, cx - w / 2, y, w, color);
        }
    }

    // ================================================================= przewijanie

    /** Pionowy pasek przewijania - widoczny i aktywny tylko gdy pozycje nie mieszczą się w oknie. */
    private static final class Scroller {
        final int visible;
        int offset, x, y, h, total;

        Scroller(int visible) {
            this.visible = visible;
        }

        int max() { return Math.max(0, total - visible); }

        void clamp() { offset = Math.max(0, Math.min(offset, max())); }

        void scroll(int d) { offset += d; clamp(); }

        void ensureVisible(int i) {
            if (i < offset) offset = i;
            else if (i >= offset + visible) offset = i - visible + 1;
            clamp();
        }

        int thumbH() { return Math.min(h, Math.max(12, h * visible / Math.max(total, 1))); }

        int thumbY() {
            int m = max();
            return m == 0 ? y : y + (h - thumbH()) * offset / m;
        }

        boolean overTrack(double mx, double my) {
            return total > visible && mx >= x && mx < x + SB_W && my >= y && my < y + h;
        }

        void dragTo(double my) {
            int m = max();
            if (m == 0) return;
            double f = (my - y - thumbH() / 2.0) / Math.max(1, h - thumbH());
            offset = (int) Math.round(f * m);
            clamp();
        }

        void draw(GuiGraphics g) {
            tex(g, Tex.SCROLL_TRACK, x, y, SB_W, h);
            if (total > visible) {
                tex(g, Tex.SCROLL_THUMB, x, thumbY(), SB_W, thumbH());
            }
        }
    }
}
