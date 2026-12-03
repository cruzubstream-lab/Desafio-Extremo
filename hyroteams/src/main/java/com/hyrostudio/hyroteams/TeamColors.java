package com.hyrostudio.hyroteams;

/** Los 50 colores de equipo. Cada color solo lo puede usar un equipo a la vez. */
public final class TeamColors {
    private TeamColors() {}

    public static final String[] NAMES = {
            "Rojo", "Carmesí", "Granate", "Coral", "Salmón", "Naranja", "Mandarina", "Ámbar", "Dorado", "Amarillo",
            "Limón", "Lima", "Verde claro", "Verde", "Esmeralda", "Bosque", "Oliva", "Menta", "Turquesa", "Aguamarina",
            "Cian", "Celeste", "Cielo", "Azul", "Azul real", "Marino", "Cobalto", "Índigo", "Violeta", "Púrpura",
            "Lavanda", "Orquídea", "Magenta", "Fucsia", "Rosa", "Rosa chicle", "Frambuesa", "Vino", "Chocolate", "Marrón",
            "Café", "Arena", "Beige", "Bronce", "Cobre", "Plata", "Gris", "Pizarra", "Blanco", "Negro",
    };

    public static final int[] RGB = {
            0xFF3B3B, 0xDC143C, 0x9B1B30, 0xFF7F50, 0xFA8072, 0xFF8C1A, 0xFFA64D, 0xFFBF00, 0xFFD24A, 0xFFFF55,
            0xE4F75A, 0xB8F25A, 0x7CF27C, 0x3CCB3C, 0x2ECC71, 0x228B22, 0x9ACD32, 0x98FFCC, 0x40E0D0, 0x7FFFD4,
            0x55FFFF, 0x87CEFA, 0x5DADEC, 0x3F7BFF, 0x4169E1, 0x2B4C9F, 0x2E5FD8, 0x6A5ACD, 0x9B59FF, 0xA020F0,
            0xC8A2FF, 0xDA70D6, 0xFF55FF, 0xFF2E9A, 0xFF9EC8, 0xFF69B4, 0xE3256B, 0x8E2445, 0xA0522D, 0x8B5A2B,
            0xC08A5B, 0xE8C98E, 0xF5E6C4, 0xCD7F32, 0xB87333, 0xC9CED6, 0x9AA0A8, 0x6F7C8A, 0xFFFFFF, 0x3A3A3A,
    };

    public static int count() { return RGB.length; }

    public static boolean valid(int i) { return i >= 0 && i < RGB.length; }

    public static int rgb(int i) { return valid(i) ? RGB[i] : 0xFFFFFF; }

    public static String name(int i) { return valid(i) ? NAMES[i] : "?"; }
}
