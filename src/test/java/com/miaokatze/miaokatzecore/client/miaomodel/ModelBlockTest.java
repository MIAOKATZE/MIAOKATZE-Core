// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

import org.junit.jupiter.api.Test;

class ModelBlockTest {

    @Test
    void exactSlicesWithAndWithoutChecksums() throws IOException {
        Random random = new Random(49);
        for (int size : new int[] { 0, 1, 32, 8192, 65537 }) {
            byte[] data = new byte[size];
            random.nextBytes(data);
            CRC32 crc = new CRC32();
            crc.update(data);
            int checksum = (int) crc.getValue();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            bytes.write(42);
            try (DeflaterOutputStream stream = new DeflaterOutputStream(bytes)) {
                stream.write(data);
            }
            int packed = bytes.size() - 1;
            bytes.write(0);
            byte[] source = bytes.toByteArray();
            assertArrayEquals(data, ModelBlock.inflate(source, 1, packed, size, size));
            assertArrayEquals(data, ModelBlock.inflate(source, 1, packed, size, size, checksum));
            assertThrows(IOException.class, () -> ModelBlock.inflate(source, 1, packed, size, size, ~checksum));
            assertThrows(IOException.class, () -> ModelBlock.inflate(source, 1, packed - 1, size, size));
            assertThrows(IOException.class, () -> ModelBlock.inflate(source, 1, packed + 1, size, size));
            assertThrows(IOException.class, () -> ModelBlock.inflate(source, 1, packed, size - 1, size));
            assertThrows(IOException.class, () -> ModelBlock.inflate(source, 1, packed, size + 1, size + 1));
            assertThrows(IOException.class, () -> ModelBlock.inflate(source, 1, packed, size, size - 1));
            source[packed] ^= 1;
            assertThrows(IOException.class, () -> ModelBlock.inflate(source, 1, packed, size, size));
        }
    }

    @Test
    void validateSpansBeforeAllocation() {
        byte[] data = new byte[8];
        assertThrows(IOException.class, () -> ModelBlock.inflate(data, -1, 4, 4, 4));
        assertThrows(IOException.class, () -> ModelBlock.inflate(data, Integer.MAX_VALUE, 4, 4, 4));
        assertThrows(IOException.class, () -> ModelBlock.inflate(data, 1, Integer.MAX_VALUE, 4, 4));
        assertThrows(IOException.class, () -> ModelBlock.inflate(data, 0, 8, Integer.MAX_VALUE, 4));
        assertThrows(IOException.class, () -> ModelBlock.inflate(data, 0, 0, 0, 0));
    }
}
