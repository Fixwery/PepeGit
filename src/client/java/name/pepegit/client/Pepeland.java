package name.pepegit.client;

import java.util.Locale;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;

/** Detects that the player is actually playing on pepeland. */
public final class Pepeland {
	public static final String HOST = "play.pepeland.net";
	/** Alternative registration addresses that also count as pepeland. */
	public static final String[] ALT_HOSTS = { "alt.pepeland.net", "alt2.pepeland.net" };

	private static volatile boolean connected = false;

	private Pepeland() {
	}

	public static void registerEvents() {
		ClientPlayConnectionEvents.JOIN.register(Pepeland::onJoin);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			connected = false;
			ActivityTracker.flush();
		});
	}

	private static void onJoin(ClientPacketListener handler, PacketSender sender, Minecraft client) {
		ActivityTracker.init(client.gameDirectory);
		connected = isPepeland(client.getCurrentServer());
		if (connected) {
			// Just showing up counts as activity for that day.
			ActivityTracker.markVisit();
		}
	}

	public static boolean isConnected() {
		return connected;
	}

	public static boolean isPepeland(ServerData server) {
		if (server == null) {
			return false;
		}
		return isPepelandAddress(server.ip)
				|| (server.name != null && server.name.toLowerCase(Locale.ROOT).contains("pepeland"));
	}

	public static boolean isPepelandAddress(String address) {
		if (address == null) {
			return false;
		}
		String host = address.trim().toLowerCase(Locale.ROOT);
		int path = host.indexOf('/');
		if (path >= 0) {
			host = host.substring(path + 1);
		}
		int colon = host.lastIndexOf(':');
		if (colon > 0 && host.substring(colon + 1).chars().allMatch(Character::isDigit)) {
			host = host.substring(0, colon);
		}
		while (host.endsWith(".")) {
			host = host.substring(0, host.length() - 1);
		}
		if (host.equals(HOST) || host.equals("pepeland.net") || host.endsWith(".pepeland.net")) {
			return true;
		}
		for (String alt : ALT_HOSTS) {
			if (host.equals(alt)) {
				return true;
			}
		}
		return false;
	}
}
