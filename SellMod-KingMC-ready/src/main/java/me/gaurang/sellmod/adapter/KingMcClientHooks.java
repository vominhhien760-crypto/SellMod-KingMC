package me.gaurang.sellmod.adapter;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.gaurang.sellmod.core.listing.ListingTracker;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.network.chat.Component;

import java.util.regex.Pattern;

/** KingMC-specific command guard and sale notifications. */
public final class KingMcClientHooks {
    private static final Pattern AH_SELL_COMMAND = Pattern.compile(
            "(?i)^\\s*ah\\s+sell\\s+(?!log(?:\\s|$))\\S+.*$");

    private KingMcClientHooks() {
    }

    public static void register(FabricFeedback feedback) {
        registerClientCommands();

        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            if (!AH_SELL_COMMAND.matcher(command).matches()) return true;

            ListingTracker.ReservationResult result = ListingTracker.reserveListing();
            if (result == ListingTracker.ReservationResult.RESERVED) return true;

            if (result == ListingTracker.ReservationResult.BASELINE_REQUIRED) {
                feedback.toast("KingMC • Chưa đồng bộ", "Kiểm tra số đơn đang bán, rồi nhập /sellmod listings <0-15>");
            } else {
                feedback.toast("KingMC • Đã đủ 15 đơn", "Bạn cần chờ có người mua một đơn trước khi đăng tiếp");
            }
            return false;
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> processMessage(message.getString(), feedback));
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
                processMessage(message.getString(), feedback));
    }

    public static void tick() {
        ListingTracker.tick();
    }

    private static void registerClientCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("sellmod")
                        .then(ClientCommandManager.literal("listings")
                                .then(ClientCommandManager.argument("count",
                                                IntegerArgumentType.integer(0, ListingTracker.MAX_ACTIVE_LISTINGS))
                                        .executes(context -> {
                                            int count = IntegerArgumentType.getInteger(context, "count");
                                            ListingTracker.setCurrentListings(count);
                                            context.getSource().sendFeedback(Component.literal(
                                                    "§aSellMod: đã đồng bộ " + count + "/15 đơn đang bán."));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("status").executes(context -> {
                            if (!ListingTracker.baselineInitialized()) {
                                context.getSource().sendFeedback(Component.literal(
                                        "§eChưa đồng bộ số đơn. Dùng /sellmod listings <0-15>."));
                            } else {
                                context.getSource().sendFeedback(Component.literal(
                                        "§aĐang bán: " + ListingTracker.activeListings() + "/15"
                                                + " §7(đang chờ xác nhận: " + ListingTracker.pendingListings() + ")"));
                            }
                            return 1;
                        }))
                        .executes(context -> {
                            context.getSource().sendFeedback(Component.literal(
                                    "§eLệnh: /sellmod listings <0-15> hoặc /sellmod status"));
                            return 1;
                        })));
    }

    private static void processMessage(String message, FabricFeedback feedback) {
        ListingTracker.SaleNotice notice = ListingTracker.processServerMessage(message);
        if (notice != null) {
            feedback.toast(notice.title(), notice.detail());
        }
    }
}
