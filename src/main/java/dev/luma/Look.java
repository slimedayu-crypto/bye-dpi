package dev.luma;

import android.graphics.*;

final class Look {
    final String name;
    final int art, bg, surface, accent, sky, haze, sun, ridge, ink, text, dim, line, tint, onAccent;
    final boolean light;
    final int radius;
    final Typeface title;

    Look(String name,int art,int bg,int accent,int sky,int haze,int sun,int ridge,int ink) {
        this.name=name; this.art=art;
        this.bg=solid(bg); this.accent=solid(accent); this.sky=solid(sky);
        this.haze=solid(haze); this.sun=solid(sun); this.ridge=solid(ridge); this.ink=solid(ink);
        light=Color.luminance(this.bg)>.46f;
        surface=light?Color.WHITE:mix(this.bg,this.ridge,.18f);
        text=light?this.ink:0xfff5f6fa;
        dim=mix(text,this.bg,.30f);
        tint=mix(surface,this.accent,light?.09f:.13f);
        line=mix(surface,text,.12f);
        onAccent=Color.luminance(this.accent)>.32?0xff141a21:Color.WHITE;
        radius=(art==6||art==8)?6:(art==3||art==4||art==9)?26:19;
        title=Typeface.create(art==6?"monospace":art==4||art==7||art==10?"serif":"sans-serif-medium",
                art==6?Typeface.BOLD:Typeface.NORMAL);
    }
    static int solid(int rgb) { return rgb|0xff000000; }
    static int mix(int a,int b,float f) {
        return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),
                (int)(Color.green(a)*(1-f)+Color.green(b)*f),
                (int)(Color.blue(a)*(1-f)+Color.blue(b)*f));
    }
    static int alpha(int color,int a) { return (color&0xffffff)|(a<<24); }

    static final Look[] ALL={
        new Look("Перевал",0,0x101722,0xffb487,0x1e294b,0xff9972,0xffefbd,0x925876,0x101722),
        new Look("Полюс",1,0x081f25,0x66efcd,0x021435,0x25768a,0xc4ffff,0x27899a,0x081b27),
        new Look("Сатурн",2,0x18152a,0xb8a2ff,0x120e32,0x98528b,0xffdca4,0x86419e,0x121025),
        new Look("Мегаполис",3,0x101228,0xed8ae6,0x22184a,0xfc568c,0xffcb8a,0x523e97,0x0e1128),
        new Look("Шёлк",4,0xfff6e6,0xa94122,0x4c3754,0xf8ac84,0xffedb7,0xcb694e,0x341d2a),
        new Look("Резонанс",5,0x0c1621,0x49ceff,0x071227,0x1e519c,0xa8fbff,0x106296,0x09111e),
        new Look("Аркада",6,0x181634,0xffdb67,0x201b53,0xe8658e,0xffe571,0x83499e,0x161435),
        new Look("Флора",7,0xf7edf1,0x993454,0x4a1f43,0xd46988,0xffdfad,0x983861,0x301829),
        new Look("Меридиан",8,0x111d19,0xbde986,0x11231e,0x2e624a,0xd5ff94,0x579558,0x0f1913),
        new Look("Пелена",9,0x131321,0xa9abff,0x171344,0x8379fa,0xdce8ff,0x574ac5,0x131321),
        new Look("Маяк",10,0xe8f2f5,0x146a90,0x132747,0x61bacc,0xffefb5,0x28587c,0x092437),
        new Look("Затмение",11,0x0f0f12,0xff784e,0x0a0911,0x8f3a32,0xffb372,0x634142,0x0f0f12),
        new Look("Глетчер",0,0xf1f5fa,0x305b9e,0x1b3663,0x95cbe8,0xfff9e6,0x628fc2,0x142941),
        new Look("Ирис",1,0x181429,0xedb2ff,0x190f43,0x674575,0xffbffa,0x7860ad,0x1a0f2d),
        new Look("Ганимед",2,0x0b1b29,0x84e7ff,0x0a1632,0x117891,0x91f9fb,0x236a87,0x071526),
        new Look("После дождя",3,0xe9eef7,0x5452bb,0x17213f,0x9d99fa,0xffd2a1,0x455dba,0x141f40),
        new Look("Караван",4,0x231912,0xf6ce87,0x2b2041,0xf7954b,0xffeda2,0xb35c33,0x241717),
        new Look("Пульс",5,0x161315,0xff7486,0x230e1c,0x922739,0xffd5bf,0x8a3946,0x161315),
        new Look("Пиксель",6,0x071d20,0x74f19e,0x0d1936,0x43bdac,0xb2efb9,0x317477,0x0c1c23),
        new Look("Лотос",7,0x17172a,0x97c9ff,0x21164d,0x5082ca,0xfcdfae,0x5c6bb6,0x10192c),
        new Look("Атлас",8,0xf4f2e8,0x357452,0x202634,0x336869,0xc6f6bc,0x77a579,0x112220),
        new Look("Лагуна",9,0xeffaf6,0x126a69,0x092337,0x32b4ae,0xd1ffec,0x05909c,0x052b35),
        new Look("Шторм",10,0x151820,0xf6c17d,0x242039,0xcc785c,0xffdda2,0x555375,0x141722),
        new Look("Корона",11,0x080e17,0xc5eaff,0x040916,0x226b9e,0xaff4ff,0x2e5166,0x080e17)
    };
}
