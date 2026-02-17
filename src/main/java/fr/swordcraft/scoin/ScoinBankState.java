package fr.swordcraft.scoin;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;

import java.util.*;

public class ScoinBankState extends PersistentState {

    private final Map<String, Long> clanBalances = new HashMap<>();
    private final Map<UUID, String> playerClan = new HashMap<>();
    private final List<String> clans = new ArrayList<>(2);

    private boolean seasonLocked = false;

    public static ScoinBankState get(MinecraftServer server) {
        ServerWorld world = server.getOverworld();
        return world.getPersistentStateManager().getOrCreate(
                ScoinBankState::fromNbt,
                ScoinBankState::new,
                "scoin_bank"
        );
    }

    // ----- CLANS -----
    public boolean clansConfigured() {
        return clans.size() == 2;
    }

    public List<String> getClans() {
        return Collections.unmodifiableList(clans);
    }

    public void setTwoClans(String clanA, String clanB) {
        clans.clear();
        clanBalances.clear();

        clans.add(normalize(clanA));
        clans.add(normalize(clanB));

        clanBalances.put(clans.get(0), 0L);
        clanBalances.put(clans.get(1), 0L);

        markDirty();
    }

    public boolean isValidClan(String clan) {
        return clans.contains(normalize(clan));
    }

    public boolean hasClan(UUID player) {
        return playerClan.containsKey(player);
    }

    public String getClan(UUID player) {
        return playerClan.get(player);
    }

    /** Join once (no free switching). */
    public boolean joinClan(UUID player, String clan) {
        String c = normalize(clan);
        if (!isValidClan(c)) return false;
        if (playerClan.containsKey(player)) return false;
        playerClan.put(player, c);
        markDirty();
        return true;
    }

    /** Admin force. */
    public void forceSetClan(UUID player, String clan) {
        String c = normalize(clan);
        if (!isValidClan(c)) return;
        playerClan.put(player, c);
        markDirty();
    }

    public void clearAllMembers() {
        playerClan.clear();
        markDirty();
    }

    // ----- BALANCES -----
    public long balance(String clan) {
        return clanBalances.getOrDefault(normalize(clan), 0L);
    }

    public void addToClan(String clan, long amount) {
        String c = normalize(clan);
        clanBalances.put(c, balance(c) + amount);
        markDirty();
    }

    public Map<String, Long> allBalances() {
        return clanBalances;
    }

    // ----- SEASON -----
    public boolean isSeasonLocked() {
        return seasonLocked;
    }

    public void setSeasonLocked(boolean locked) {
        seasonLocked = locked;
        markDirty();
    }

    public void resetSeasonKeepClans() {
        for (String c : clans) clanBalances.put(c, 0L);
        seasonLocked = false;
        markDirty();
    }

    // ----- NBT -----
    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putBoolean("seasonLocked", seasonLocked);

        NbtList clansList = new NbtList();
        for (String c : clans) {
            NbtCompound cc = new NbtCompound();
            cc.putString("name", c);
            cc.putLong("bal", clanBalances.getOrDefault(c, 0L));
            clansList.add(cc);
        }
        nbt.put("clans", clansList);

        NbtList members = new NbtList();
        for (var e : playerClan.entrySet()) {
            NbtCompound m = new NbtCompound();
            m.putUuid("uuid", e.getKey());
            m.putString("clan", e.getValue());
            members.add(m);
        }
        nbt.put("members", members);

        return nbt;
    }

    public static ScoinBankState fromNbt(NbtCompound nbt) {
        ScoinBankState st = new ScoinBankState();
        st.seasonLocked = nbt.getBoolean("seasonLocked");

        NbtList clansList = nbt.getList("clans", 10);
        for (int i = 0; i < clansList.size(); i++) {
            NbtCompound cc = clansList.getCompound(i);
            String name = normalize(cc.getString("name"));
            st.clans.add(name);
            st.clanBalances.put(name, cc.getLong("bal"));
        }

        NbtList members = nbt.getList("members", 10);
        for (int i = 0; i < members.size(); i++) {
            NbtCompound m = members.getCompound(i);
            st.playerClan.put(m.getUuid("uuid"), normalize(m.getString("clan")));
        }

        return st;
    }

    private static String normalize(String s) {
        return (s == null) ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
