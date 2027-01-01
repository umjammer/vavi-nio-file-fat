/*
 * Copyright (c) 2022 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavix.io.fat;

import java.io.IOException;
import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

import vavix.io.IOSource;


/**
 * The fat on a disk. (read only, thread unsafe)
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (umjammer)
 * @version 0.00 2022/02/07 umjammer initial version <br>
 */
class DiskFat implements Fat {

    @Serial
    private static final long serialVersionUID = 4250291482011520411L;

    private final FatType type;

    private final transient IOSource io;

    private final BiosParameterBlock bpb;

    private int fatNumber = 0;

    /** the last read fat sector */
    private final byte[] buffer;

    /** sector number of {@link #buffer} */
    private int currentFatSector = -1;

    DiskFat(IOSource io, BiosParameterBlock bpb) {
        this.type = bpb.getFatType();
        this.io = io;
        this.bpb = bpb;
        this.buffer = new byte[bpb.getBytesPerSector()];
    }

    /** */
    void setFatNumber(int fatNumber) {
        this.fatNumber = fatNumber;
    }

    /** @param position in the fat */
    private int readByte(int position) throws IOException {
        int sector = bpb.getFatStartSector(fatNumber) + position / buffer.length;
        if (sector != currentFatSector) {
            io.readSector(buffer, sector);
            currentFatSector = sector;
        }
        return buffer[position % buffer.length] & 0xff;
    }

    /** an entry of fat12 may be across 2 sectors */
    private int readShort(int position) throws IOException {
        return readByte(position) | readByte(position + 1) << 8;
    }

    @Override
    public int getClusterValue(int cluster) throws IOException {
        return switch (type) {
            case Fat32Fat -> readShort(cluster * 4) | readShort(cluster * 4 + 2) << 16;
            case Fat16Fat -> readShort(cluster * 2);
            case Fat12Fat -> readShort(cluster + cluster / 2) >> ((cluster & 1) != 0 ? 4 : 0) & 0xfff;
        };
    }

    @Override
    public Integer[] getClusterChain(int cluster) throws IOException {
        List<Integer> clusters = new ArrayList<>();
        do {
            clusters.add(cluster);
            cluster = getClusterValue(cluster);
        } while (2 <= cluster && cluster <= type.mask - 9);
        return clusters.toArray(new Integer[0]);
    }

    @Override
    public boolean isUsing(int cluster) throws IOException {
        int value = getClusterValue(cluster);
        return 2 <= value && value <= type.mask;
    }

    @Override
    public void setClusterValue(int cluster, int value) throws IOException {
        throw new UnsupportedOperationException("read only, use #useUserFat()");
    }

    @Override
    public void setClusterChain(Integer[] clusters) throws IOException {
        throw new UnsupportedOperationException("read only, use #useUserFat()");
    }

    @Override
    public String toString() {
        return type.toString();
    }
}
