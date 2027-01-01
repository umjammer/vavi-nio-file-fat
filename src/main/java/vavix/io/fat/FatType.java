/*
 * Copyright (c) 2022 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavix.io.fat;


/**
 * FatType.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (umjammer)
 * @version 0.00 2022/02/07 umjammer initial version <br>
 * @see DiskFat
 */
public enum FatType {

    /**
     * <li>0000_0000h               unused cluster
     * <li>0000_0002h ~ 0fff_fff6h  next cluster for a file
     * <li>0fff_fff7h               bad cluster
     * <li>0fff_fff8h ~ 0fff_ffffh  last cluster for a file (used 0fff_ffffh normally)
     */
    Fat32Fat(32, 0x0fff_ffff),
    /** same as {@link #Fat32Fat} but 16 bits */
    Fat16Fat(16, 0xffff),
    /** same as {@link #Fat32Fat} but 12 bits */
    Fat12Fat(12, 0x0fff);

    /** fat bits */
    final int fatSize;

    /** the max value of an entry */
    final int mask;

    FatType(int fatSize, int mask) {
        this.fatSize = fatSize;
        this.mask = mask;
    }

    public int getFatSize() {
        return fatSize;
    }
}
