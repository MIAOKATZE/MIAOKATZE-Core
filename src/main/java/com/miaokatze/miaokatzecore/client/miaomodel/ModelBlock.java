// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import java.io.IOException;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** Exact, independent zlib blocks. The caller owns the archive index and expanded byte budget. */
public final class ModelBlock {

    private ModelBlock() {}

    /** Verify the optional archive checksum over the expanded bytes, including the sign bit. */
    public static byte[] inflate(byte[] source, int offset, int packed, int raw, int limit, int crc32)
        throws IOException {
        byte[] data = inflate(source, offset, packed, raw, limit);
        CRC32 checksum = new CRC32();
        checksum.update(data);
        if ((int) checksum.getValue() != crc32) throw new IOException("Model block CRC32 mismatch");
        return data;
    }

    /** Accept exactly one complete zlib stream within the declared slice, without a preset dictionary. */
    public static byte[] inflate(byte[] source, int offset, int packed, int raw, int limit) throws IOException {
        if (offset < 0 || packed <= 0 || offset > source.length - packed || raw < 0 || raw > limit)
            throw new IOException("Invalid model block bounds");
        byte[] data = new byte[raw];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(source, offset, packed);
            int size = 0;
            while (size < raw && !inflater.finished()) {
                int count = inflater.inflate(data, size, raw - size);
                if (count == 0) throw new IOException("Incomplete model block");
                size += count;
            }
            // The trailer may still be pending when the final output byte exactly fills the buffer.
            if (!inflater.finished() && inflater.inflate(new byte[1]) != 0)
                throw new IOException("Excess model block output");
            if (size != raw || !inflater.finished() || inflater.getRemaining() != 0)
                throw new IOException("Model block length mismatch");
            return data;
        } catch (DataFormatException e) {
            throw new IOException("Invalid zlib model block", e);
        } finally {
            inflater.end();
        }
    }
}
