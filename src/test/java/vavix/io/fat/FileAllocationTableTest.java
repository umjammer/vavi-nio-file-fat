/*
 * Copyright (c) 2027 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavix.io.fat;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vavix.io.IOSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;


/**
 * FileAllocationTableTest. uses fat12 disks on memory.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2027-01-01 nsano initial version <br>
 */
class FileAllocationTableTest {

    static final int BPS = 512, FAT_SECTORS = 3, ROOT_ENTRIES = 112, TOTAL = 1440;
    static final int FAT = 1, ROOT = FAT + FAT_SECTORS * 2, DATA = ROOT + ROOT_ENTRIES * 32 / BPS;

    /** a fat12 disk, 1 sector / cluster, clusters of a file are allocated in every other cluster */
    static class MemoryDisk implements IOSource {

        final ByteBuffer image = ByteBuffer.allocate(TOTAL * BPS).order(ByteOrder.LITTLE_ENDIAN);
        int entries;

        MemoryDisk() {
            image.put(0, new byte[] {(byte) 0xeb, 0x3c, (byte) 0x90}).put(3, "MSDOS5.0".getBytes(StandardCharsets.US_ASCII));
            image.putShort(11, (short) BPS).put(13, (byte) 1).putShort(14, (short) FAT).put(16, (byte) 2);
            image.putShort(17, (short) ROOT_ENTRIES).putShort(19, (short) TOTAL).put(21, (byte) 0xf9);
            image.putShort(22, (short) FAT_SECTORS).putShort(24, (short) 9).putShort(26, (short) 2);
            image.put(38, (byte) 0x29).put(54, "FAT12   ".getBytes(StandardCharsets.US_ASCII));
            image.putShort(510, (short) 0xaa55);
        }

        void entry(String name, int attribute, int cluster, int size) {
            int p = ROOT * BPS + entries++ * 32;
            image.put(p, "%-11s".formatted(name).getBytes(StandardCharsets.US_ASCII)).put(p + 11, (byte) attribute);
            image.putShort(p + 16, (short) 0x21).putShort(p + 18, (short) 0x21).putShort(p + 24, (short) 0x21);
            image.putShort(p + 26, (short) cluster).putInt(p + 28, size);
        }

        MemoryDisk file(String name, int cluster, byte[] data) {
            entry(name, 0x20, data.length == 0 ? 0 : cluster, data.length);
            for (int p = 0; p < data.length; p += BPS, cluster += 2) {
                image.put((DATA + cluster - 2) * BPS, data, p, Math.min(BPS, data.length - p));
                int next = p + BPS < data.length ? cluster + 2 : 0xfff;
                int f = FAT * BPS + cluster * 3 / 2;
                int v = image.getShort(f) & 0xffff;
                image.putShort(f, (short) (cluster % 2 == 0 ? v & 0xf000 | next : v & 0x000f | next << 4));
            }
            return this;
        }

        @Override public int readSector(byte[] buffer, int sectorNo) {
            image.get(sectorNo * BPS, buffer, 0, BPS);
            return BPS;
        }
        @Override public int getBytesPerSector() { return BPS; }
        @Override public void setOffset(long offset) {}
    }

    static byte[] data(int size, int seed) {
        byte[] b = new byte[size];
        new Random(seed).nextBytes(b);
        return b;
    }

    static List<String> names(FileAllocationTable fat) throws IOException {
        return fat.getDirectoryEntry("\\").entries().stream().map(FileEntry::getName).toList();
    }

    static byte[] read(FileAllocationTable fat, String name) throws IOException {
        return fat.getInputStream(fat.getDirectoryEntry("\\").find(name)).readAllBytes();
    }

    @Test
    @DisplayName("file size is a multiple of the cluster size, and others")
    void sizes() throws Exception {
        for (int size : new int[] {0, 1, BPS - 1, BPS, BPS + 1, BPS * 2, BPS * 3 + 5}) {
            byte[] data = data(size, size);
            FileAllocationTable fat = new FileAllocationTable(new MemoryDisk().file("A       BIN", 2, data));
            assertArrayEquals(data, read(fat, "A.BIN"), "size: " + size);
        }
    }

    @Test
    @DisplayName("fat12 entry over fat sectors")
    void overSector() throws Exception {
        byte[] data = data(BPS * 400 + 1, 1);
        FileAllocationTable fat = new FileAllocationTable(new MemoryDisk().file("A       BIN", 3, data));
        assertArrayEquals(data, read(fat, "A.BIN"));
    }

    @Test
    @DisplayName("disks opened at the same time are independent")
    void disks() throws Exception {
        byte[] a = data(BPS * 5 + 1, 1);
        byte[] b = data(BPS * 9 + 1, 2);
        FileAllocationTable fatA = new FileAllocationTable(new MemoryDisk().file("A       BIN", 2, a));
        assertEquals(List.of("A.BIN"), names(fatA));
        FileAllocationTable fatB = new FileAllocationTable(new MemoryDisk().file("B       BIN", 7, b));
        assertEquals(List.of("B.BIN"), names(fatB));

        assertArrayEquals(a, read(fatA, "A.BIN"));
        assertArrayEquals(b, read(fatB, "B.BIN"));
        assertArrayEquals(a, read(fatA, "A.BIN"));
    }

    @Test
    @DisplayName("volume label is not a file")
    void volumeLabel() throws Exception {
        MemoryDisk disk = new MemoryDisk();
        disk.entry("LABEL", 0x08, 0, 0);
        assertEquals(List.of("A.BIN"), names(new FileAllocationTable(disk.file("A       BIN", 2, data(10, 1)))));
    }
}
