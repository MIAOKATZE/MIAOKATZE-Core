// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.holo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

class HoloDataTest {

    private static final List<String> TITLE = Arrays.asList("集合时间", "现在出发？");

    private static HoloData reload(HoloData data) {
        NBTTagCompound serialized = new NBTTagCompound();
        data.writeToNBT(serialized);
        HoloData restored = new HoloData(HoloData.KEY);
        restored.readFromNBT(serialized);
        return restored;
    }

    private static HoloView initial(HoloData data, String kind, long value) {
        return data.save("hub", 0, 0, -0.1, 64, -16.1, kind, TITLE, 20, value, 100, "是", "否", 1000);
    }

    @Test
    void failedMapStorageLoadCannotBeMistakenForANewRegistry() {
        HoloData unread = new HoloData(HoloData.KEY);
        assertFalse(unread.ready());
        assertThrows(IllegalArgumentException.class, () -> initial(unread, "text", 0));
        assertThrows(IllegalArgumentException.class, () -> unread.readFromNBT(new NBTTagCompound()));
        assertFalse(unread.ready());
        assertTrue(reload(HoloData.create()).ready());
    }

    @Property(tries = 120)
    void movingAcrossDimensionsReplacesTheIndexEvenAtNegativeBoundaries(
        @ForAll @IntRange(min = -29999999, max = 29999999) int x,
        @ForAll @IntRange(min = -29999999, max = 29999999) int z) {
        HoloData data = HoloData.create();
        HoloView a = initial(data, "text", 0);
        assertTrue(
            data.at(0, -1, -2)
                .contains(a.id));
        HoloView b = data.save(a.id, a.revision, 7, x + 0.5, 80, z + 0.5, "notice", TITLE, 96, 0, 0, "", "", 2000);
        assertTrue(
            data.at(0, -1, -2)
                .isEmpty());
        assertTrue(
            data.at(7, Math.floorDiv(x, 16), Math.floorDiv(z, 16))
                .contains(b.id));
        HoloData restored = reload(data);
        assertEquals(TITLE, restored.get(a.id).lines);
        assertEquals(b.revision, restored.get(a.id).revision);
        assertThrows(IllegalArgumentException.class, () -> restored.remove(a.id, a.revision));
        restored.remove(b.id, b.revision);
        assertTrue(
            restored.at(7, b.chunkX(), b.chunkZ())
                .isEmpty());
        HoloView c = initial(reload(restored), "text", 0);
        assertTrue(c.revision > b.revision);
    }

    @Property(tries = 100)
    void aVoteSurvivesSavingAndRangeChangesButNotReplacingTheQuestion(@ForAll boolean first,
        @ForAll @IntRange(min = 4, max = 96) int range) {
        HoloData data = HoloData.create();
        HoloView a = initial(data, "vote", 9999);
        UUID owner = new UUID(1, 1), other = new UUID(2, 2);
        assertEquals(0, a.value + a.max);
        HoloView cast = data.cast(a.id, a.revision, owner, first);
        assertEquals(first ? 1 : 0, cast.value);
        assertNull(data.cast(a.id, a.revision, owner, !first));
        HoloView second = data.cast(a.id, a.revision, other, !first);
        assertEquals(1, second.value);
        assertEquals(1, second.max);
        assertFalse(
            second.encode()
                .hasKey("voters"));
        HoloData restored = reload(data);
        HoloView b = restored.save(a.id, a.revision, 0, 0, 64, 0, "vote", TITLE, range, 999, 999, "是", "否", 3000);
        assertEquals(2, b.value + b.max);
        assertNull(restored.cast(b.id, b.revision, owner, first));
        assertThrows(IllegalArgumentException.class, () -> restored.cast(a.id, a.revision, owner, first));
        HoloView c = restored.save(
            a.id,
            b.revision,
            0,
            0,
            64,
            0,
            "vote",
            Collections.singletonList("出发吗？"),
            range,
            999,
            999,
            "是",
            "否",
            5000);
        assertEquals(0, c.value + c.max);
        assertEquals(1, restored.cast(c.id, c.revision, owner, true).value);
    }

    @Property(tries = 100)
    void countdownEditsDoNotExtendDeadlines(@ForAll @IntRange(min = 1, max = 31536000) int seconds) {
        HoloData data = HoloData.create();
        HoloView a = initial(data, "countdown", seconds);
        assertEquals(1000L + seconds * 1000L, a.value);
        assertEquals(
            a.value,
            reload(data).save(a.id, a.revision, 0, 1, 64, 2, "countdown", TITLE, 24, 0, 0, "", "", 60000).value);
    }

    @Test
    void invalidEditsAreAtomicAndCannotEraseVotes() {
        HoloData data = HoloData.create();
        HoloView poll = initial(data, "vote", 0);
        UUID player = new UUID(3, 4);
        HoloView voted = data.cast("hub", poll.revision, player, true);
        data.setDirty(false);
        assertThrows(
            IllegalArgumentException.class,
            () -> data.save("hub", poll.revision, 0, 0, 0, 0, "progress", TITLE, 24, 11, 10, "", "", 1000));
        assertThrows(
            IllegalArgumentException.class,
            () -> data.save("hub", poll.revision, 0, Double.NaN, 64, 2, "notice", TITLE, 24, 0, 0, "", "", 1000));
        assertThrows(IllegalArgumentException.class, () -> initial(data, "log", 0));
        assertSame(voted, data.get("hub"));
        assertNull(data.cast("hub", poll.revision, player, false));
        assertFalse(data.isDirty());
    }

    @Test
    void votingRequiresFacingTheBottomRowAtShortRange() {
        assertTrue(Holograms.targetsRow(1, 0, 4, 0, 0, 24));
        assertTrue(Holograms.targetsRow(-4, 0, 0, 90, 0, 24));
        assertFalse(Holograms.targetsRow(0, 0, -4, 0, 0, 24));
        assertFalse(Holograms.targetsRow(0, 0, 5, 0, 0, 4));
        assertTrue(Holograms.targetsRow(0, 0, 6, 0, 0, 96));
        assertFalse(Holograms.targetsRow(0, 0, 6.01, 0, 0, 96));
        assertFalse(Holograms.targetsRow(0, 1, 4, 0, 0, 24));
        assertFalse(Holograms.targetsRow(3, 0, 4, 0, 0, 24));
    }

    @Test
    void localActionLabelsReuseTheTwoChoicesWithoutEnteringAnyDirectory() {
        List<String> copy = new java.util.ArrayList<>(TITLE);
        HoloView label = HoloView.localActions(copy, "8 / 24", "采收", "详情", 8);
        copy.clear();
        assertEquals(TITLE, label.lines);
        assertEquals("8 / 24", label.actionHint);
        assertEquals("采收", label.yes);
        assertEquals("详情", label.no);
        assertThrows(IllegalArgumentException.class, label::encode);
        assertThrows(IllegalArgumentException.class, () -> HoloView.localActions(TITLE, " ", "a", "b", 8));
        assertThrows(IllegalArgumentException.class, () -> HoloView.localActions(TITLE, "c", "a", "a", 8));
        assertThrows(IllegalArgumentException.class, () -> HoloView.localActions(TITLE, "c", "abcdefghi", "b", 8));
        assertNull(HoloView.localCountdown(TITLE, 100, 8).actionHint);
    }
}
