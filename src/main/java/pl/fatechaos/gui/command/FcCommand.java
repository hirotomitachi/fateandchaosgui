package pl.fatechaos.gui.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import pl.fatechaos.gui.FateChaosGui;
import pl.fatechaos.gui.config.Merchant;
import pl.fatechaos.gui.config.ModConfigs;
import pl.fatechaos.gui.logic.MerchantService;
import pl.fatechaos.gui.logic.Money;
import pl.fatechaos.gui.logic.MoneyData;

import java.util.List;
import java.util.UUID;

/**
 * /fc gui &lt;gracz&gt; &lt;kupiec&gt;                      (op)
 * /fc money                                       (każdy - własne saldo)
 * /fc money &lt;gracz&gt;                               (op)
 * /fc money &lt;gracz&gt; add|remove|set &lt;kwota&gt;        (op)
 * /fc reload                                      (op)
 */
public final class FcCommand {
    private FcCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("fc");

        root.then(Commands.literal("gui")
                .requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("merchant", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(ModConfigs.merchantNames(), b))
                                .executes(FcCommand::openGui))));

        root.then(Commands.literal("money")
                .executes(FcCommand::moneySelf)
                .then(Commands.argument("player", EntityArgument.player())
                        .requires(s -> s.hasPermission(2))
                        .executes(FcCommand::moneyOther)
                        .then(Commands.literal("add")
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                        .executes(c -> modify(c, Op.ADD))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                        .executes(c -> modify(c, Op.REMOVE))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                        .executes(c -> modify(c, Op.SET))))));

        root.then(Commands.literal("reload")
                .requires(s -> s.hasPermission(2))
                .executes(FcCommand::reload));

        d.register(root);
    }

    private static String symbol() {
        return ModConfigs.settings().currencySymbol;
    }

    private static int openGui(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String name = StringArgumentType.getString(ctx, "merchant");
        Merchant m = ModConfigs.merchant(name);
        if (m == null) {
            ctx.getSource().sendFailure(Component.translatable("fatechaosgui.cmd.unknown_merchant", name));
            return 0;
        }
        MerchantService.open(target, m);
        // informacja tylko w konsoli / logu serwera - bez wiadomości na czacie
        FateChaosGui.LOGGER.info("Opened merchant GUI '{}' for player {}", m.displayName, target.getGameProfile().getName());
        return 1;
    }

    private static int moneySelf(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        long bal = MoneyData.get(ctx.getSource().getServer()).get(p.getUUID());
        ctx.getSource().sendSuccess(() -> Component.translatable("fatechaosgui.cmd.money_self", Money.format(bal, symbol())), false);
        return (int) Math.min(Integer.MAX_VALUE, bal);
    }

    private static int moneyOther(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
        long bal = MoneyData.get(ctx.getSource().getServer()).get(t.getUUID());
        ctx.getSource().sendSuccess(() -> Component.translatable("fatechaosgui.cmd.money_other", t.getName(), Money.format(bal, symbol())), false);
        return (int) Math.min(Integer.MAX_VALUE, bal);
    }

    private enum Op { ADD, REMOVE, SET }

    private static int modify(CommandContext<CommandSourceStack> ctx, Op op) throws CommandSyntaxException {
        ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
        long cents = Money.fromDouble(DoubleArgumentType.getDouble(ctx, "amount"));
        MoneyData data = MoneyData.get(ctx.getSource().getServer());
        UUID id = t.getUUID();
        switch (op) {
            case ADD -> data.add(id, cents);
            case REMOVE -> data.removeUpTo(id, cents);
            case SET -> data.set(id, cents);
        }
        long now = data.get(id);
        ctx.getSource().sendSuccess(() -> Component.translatable("fatechaosgui.cmd.money_changed", t.getName(), Money.format(now, symbol())), true);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        List<String> problems = ModConfigs.load();
        ctx.getSource().sendSuccess(() -> Component.translatable("fatechaosgui.cmd.reloaded",
                ModConfigs.merchantNames().size()), true);
        for (String p : problems) {
            ctx.getSource().sendFailure(Component.literal("[fatechaosgui] " + p));
        }
        return problems.isEmpty() ? 1 : 0;
    }
}
