// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

/** Slice publication phase; backend capability is reported separately. */
public enum SliceState {
    DISABLED,
    PREVIEW,
    APPLYING,
    READY,
    RESTORING
}
