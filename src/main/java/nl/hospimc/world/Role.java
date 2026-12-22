package nl.hospimc.world;

import java.util.List;

/**
 * What someone may do in their hospital. Separate from the career {@link nl.hospimc.career.Rank}, and without perks:
 * the owner hands roles out in the Members tab or with /medbro hospital role.
 */
public enum Role {
    ARTS("Arts", List.of("Builds, takes calls, and uses the rooms, shops and storage.", "Every new member starts here.")),
    ZIEKENHUISMANAGER("Ziekenhuismanager", List.of("Everything an Arts can do, plus:", "• buys upgrades and rooms, and hires staff", "• invites people, and fires Artsen",
            "No medical knowledge required.")),
    HOOFDGENEESHEER("Hoofdgeneesheer", List.of("The owner. Everything a Ziekenhuismanager can do, plus:", "• hands out roles, and fires managers", "• renames the hospital, changes its settings and moves the desk", "• can hand the hospital over to a colleague"));

    public final String displayName;
    /** What the role can do, one line each. */
    public final List<String> can;

    Role(String displayName, List<String> can) {
        this.displayName = displayName;
        this.can = can;
    }

    /** May spend on upgrades and staff, invite people and fire Artsen. */
    public boolean manages() { return this != ARTS; }

    /** May fire someone with the other role: always someone below you. */
    public boolean mayFire(Role other) { return manages() && compareTo(other) > 0; }
}
