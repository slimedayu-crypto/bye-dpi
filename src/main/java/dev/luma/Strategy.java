package dev.luma;

import java.nio.ByteBuffer;

/** Reframe the first TLS ClientHello only. The authenticated handshake is unchanged. */
enum Strategy {
    EDGE("Кромка", "Перед именем сервера"),
    CENTER("Призма", "Внутри имени сервера"),
    DOUBLE("Спектр", "Два разреза ClientHello"),
    EARLY("Импульс", "После первого байта"),
    WIDE("Каскад", "Короткие записи по 32 байта"),
    PLAIN("Контроль", "Без разделения TLS");

    final String title, hint;
    Strategy(String title, String hint) { this.title = title; this.hint = hint; }

    // 0 means incomplete. Invalid, oversized or unrelated traffic is passed as-is.
    int needed(ByteBuffer data) {
        if (this == PLAIN || (data.position() > 0 && data.get(0) != 22)) return -1;
        if (data.position() < 5) return 0;
        int len = u16(data, 3);
        if (data.get(1) != 3 || len < 5 || len > 16384) return -1;
        if (data.position() > 5 && data.get(5) != 1) return -1;
        return data.position() < len + 5 ? 0 : len + 5;
    }

    private static int u16(ByteBuffer b, int p) { return b.getShort(p) & 65535; }

    private static int name(ByteBuffer b, int end) {
        // header + handshake header + version + random + session id
        int i = 43;
        if (end <= i) return -1;
        i += 1 + (b.get(i) & 255);
        if (i+2 > end) return -1;
        i += 2 + u16(b,i);
        if (i >= end) return -1;
        i += 1 + (b.get(i) & 255);
        if (i+2 > end) return -1;
        end = Math.min(end, i + 2 + u16(b,i));
        i += 2;
        while (i+4 <= end) {
            int n = u16(b,i+2);
            if (i+4+n > end) break;
            if (u16(b,i) == 0 && n >= 7 && b.get(i+6) == 0) {
                int size = u16(b, i+7);
                if (size > 1 && size + 5 <= n) return i+9;
            }
            i += n+4;
        }
        return -1;
    }

    ByteBuffer frame(ByteBuffer input, int end) {
        input.flip();
        if (end < 0 || this == PLAIN) return input;
        int sni = name(input, end);
        int cut = sni > 0 ? sni : 5 + (end - 5) / 2;
        if (this == CENTER && sni > 0) cut += u16(input,sni-2)/2;
        if (this == EARLY) cut = 6;
        int extra = this == WIDE ? (end - 6)/32 : this == DOUBLE ? 2 : 1;
        ByteBuffer out = ByteBuffer.allocate(input.remaining() + extra*5);
        int pos = 5;
        while (pos < end) {
            int next = this == WIDE ? Math.min(pos+32, end) :
                    this == DOUBLE && pos == 5 ? 6 : pos < cut ? cut : end;
            out.put((byte)22).put(input.get(1)).put(input.get(2)).putShort((short)(next-pos));
            out.put(input.array(),pos,next-pos);
            pos = next;
        }
        input.position(end);
        out.put(input);
        out.flip();
        return out;
    }
}
