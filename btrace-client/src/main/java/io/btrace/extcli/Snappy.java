/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.btrace.extcli;

import java.io.IOException;

/**
 * Decodes raw (block-format) Snappy, the format of the attestation bundles GitHub serves from an
 * attestation's {@code bundle_url} ({@code application/x-snappy}).
 *
 * <p>The format is a varint of the uncompressed length followed by literal and copy elements; see
 * the format description in the Snappy repository ({@code format_description.txt}).
 */
final class Snappy {
  private static final int MAX = 64 << 20;

  private Snappy() {}

  static byte[] decompress(byte[] in) throws IOException {
    try {
      return decode(in);
    } catch (ArrayIndexOutOfBoundsException e) {
      throw new IOException("Truncated Snappy data", e);
    }
  }

  private static byte[] decode(byte[] in) throws IOException {
    int[] pos = {0};
    long len = varint(in, pos);
    if (len > MAX) {
      throw new IOException("Snappy data claims " + len + " bytes");
    }
    byte[] out = new byte[(int) len];
    int o = 0;
    int p = pos[0];
    while (p < in.length) {
      int tag = in[p++] & 0xff;
      int type = tag & 3;
      if (type == 0) {
        int n = tag >>> 2;
        if (n >= 60) {
          int bytes = n - 59;
          need(in, p, bytes);
          n = 0;
          for (int k = 0; k < bytes; k++) {
            n |= (in[p++] & 0xff) << (8 * k);
          }
        }
        n += 1;
        if (n < 0 || p + n > in.length || o + n > out.length) {
          throw new IOException("Corrupt Snappy literal");
        }
        System.arraycopy(in, p, out, o, n);
        p += n;
        o += n;
      } else {
        int n;
        int off;
        if (type == 1) {
          n = ((tag >>> 2) & 7) + 4;
          need(in, p, 1);
          off = ((tag >>> 5) << 8) | (in[p++] & 0xff);
        } else if (type == 2) {
          n = (tag >>> 2) + 1;
          need(in, p, 2);
          off = (in[p] & 0xff) | ((in[p + 1] & 0xff) << 8);
          p += 2;
        } else {
          n = (tag >>> 2) + 1;
          need(in, p, 4);
          off =
              (in[p] & 0xff)
                  | ((in[p + 1] & 0xff) << 8)
                  | ((in[p + 2] & 0xff) << 16)
                  | ((in[p + 3] & 0xff) << 24);
          p += 4;
        }
        if (off <= 0 || off > o || o + n > out.length) {
          throw new IOException("Corrupt Snappy copy");
        }
        for (int k = 0; k < n; k++) {
          out[o] = out[o - off];
          o++;
        }
      }
    }
    if (o != out.length) {
      throw new IOException("Snappy data ends at " + o + " of " + out.length + " bytes");
    }
    return out;
  }

  /** Fails unless {@code in} holds {@code count} more bytes from {@code p}. */
  private static void need(byte[] in, int p, int count) throws IOException {
    if (count > in.length - p) {
      throw new IOException("Snappy data ends inside a tag");
    }
  }

  private static long varint(byte[] in, int[] pos) throws IOException {
    long v = 0;
    int shift = 0;
    while (true) {
      if (pos[0] >= in.length || shift > 35) {
        throw new IOException("Corrupt Snappy length");
      }
      int b = in[pos[0]++] & 0xff;
      v |= (long) (b & 0x7f) << shift;
      if (b < 0x80) {
        return v;
      }
      shift += 7;
    }
  }
}
