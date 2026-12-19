package nl.hospimc.career;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Per-player career state, saved with the player and kept on death. */
public record CareerData(Rank rank, int xp, int kills, int deaths, boolean starterGiven, long lastReissue) {
    public static final CareerData DEFAULT = new CareerData(Rank.ASPIRANT, 0, 0, 0, false, -1000000L);

    private static final Codec<Rank> RANK_CODEC = Codec.STRING.xmap(
            s -> { Rank r = Rank.byId(s); return r == null ? Rank.ASPIRANT : r; }, Rank::id);

    public static final Codec<CareerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            RANK_CODEC.fieldOf("rank").forGetter(CareerData::rank),
            Codec.INT.fieldOf("xp").forGetter(CareerData::xp),
            Codec.INT.optionalFieldOf("kills", 0).forGetter(CareerData::kills),
            Codec.INT.optionalFieldOf("deaths", 0).forGetter(CareerData::deaths),
            Codec.BOOL.optionalFieldOf("starter_given", false).forGetter(CareerData::starterGiven),
            Codec.LONG.optionalFieldOf("last_reissue", -1000000L).forGetter(CareerData::lastReissue)
    ).apply(i, CareerData::new));

    public CareerData withRank(Rank r) { return new CareerData(r, xp, kills, deaths, starterGiven, lastReissue); }
    public CareerData addXp(int n) { return new CareerData(rank, Math.max(0, xp + n), kills, deaths, starterGiven, lastReissue); }
    public CareerData addKill() { return new CareerData(rank, xp, kills + 1, deaths, starterGiven, lastReissue); }
    public CareerData addDeath() { return new CareerData(rank, xp, kills, deaths + 1, starterGiven, lastReissue); }
    public CareerData withStarterGiven() { return new CareerData(rank, xp, kills, deaths, true, lastReissue); }
    public CareerData withLastReissue(long t) { return new CareerData(rank, xp, kills, deaths, starterGiven, t); }
}
