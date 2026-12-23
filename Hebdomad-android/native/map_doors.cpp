// Native in-engine map door markers matching Symbian3rd.exe (0x5c1c8..0x5c5f4).
// Renders original res.spk UI sprites door01.stx (horizontal) and door02.stx (vertical)
// directly inside engine.arm map rendering (0xf9e88 -> 0xf97b4) using Game::doors (game+0x24).
#include "port.h"
#include <cstdint>
#include <cstring>

namespace {

struct MapDoorEntry {
    uint16_t id;
    int16_t x;
    int16_t y;
    int8_t floor;
    int8_t group;
    uint8_t orient; // 0 = door01.stx (horizontal 3x10x6), 1 = door02.stx (vertical 3x6x10)
};

static constexpr MapDoorEntry kMapDoors[] = {
    {10001, 13, 188, 1, 0, 0},
    {10002, 13, 204, 1, 0, 0},
    {10003, 39, 203, 1, 0, 0},
    {10004, 120, 164, 1, 0, 0},
    {10005, 151, 204, 1, 0, 0},
    {10006, 90, 194, 1, 0, 1},
    {10007, 90, 228, 1, 0, 1},
    {10008, 202, 184, 1, 0, 0},
    {10009, 209, 199, 1, 0, 0},
    {10010, 225, 234, 1, 0, 1},
    {10011, 238, 249, 1, 0, 1},
    {10012, 146, 250, 1, 0, 1},
    {10013, 275, 70, 1, 0, 0},
    {10015, 257, 160, 1, 0, 1},
    {10016, 257, 192, 1, 0, 1},
    {10017, 261, 229, 1, 0, 1},
    {10018, 287, 248, 1, 0, 0},
    {10019, 238, 307, 1, 0, 1},
    {10020, 238, 389, 1, 0, 1},
    {10021, 332, 307, 1, 0, 1},
    {10022, 332, 390, 1, 0, 1},
    {10023, 281, 401, 1, 0, 0},
    {10024, 281, 322, 1, 0, 0},
    {10025, 322, 249, 1, 0, 1},
    {10026, 363, 206, 1, 0, 1},
    {10027, 342, 174, 1, 0, 0},
    {10028, 381, 174, 1, 0, 0},
    {10029, 383, 135, 1, 0, 0},
    {10030, 383, 116, 1, 0, 0},
    {10031, 433, 231, 1, 0, 0},
    {10032, 433, 214, 1, 0, 0},
    {10033, 434, 150, 1, 0, 0},
    {10034, 463, 231, 1, 0, 0},
    {10035, 550, 308, 1, 0, 0},
    {10036, 474, 175, 1, 0, 1},
    {10037, 447, 127, 1, 0, 0},
    {10038, 459, 93, 1, 0, 0},
    {10039, 485, 145, 1, 0, 0},
    {10040, 507, 212, 1, 0, 1},
    {10041, 539, 172, 1, 0, 0},
    {10042, 539, 189, 1, 0, 0},
    {10043, 538, 237, 1, 0, 0},
    {10044, 538, 256, 1, 0, 0},
    {10045, 582, 182, 1, 0, 1},
    {10046, 610, 163, 1, 0, 1},
    {10047, 42, 154, 2, 0, 1},
    {10048, 42, 207, 2, 0, 1},
    {10049, 59, 181, 2, 0, 1},
    {10050, 58, 151, 2, 0, 1},
    {10051, 118, 204, 2, 0, 0},
    {10052, 92, 226, 2, 0, 1},
    {10053, 92, 268, 2, 0, 1},
    {10054, 164, 267, 2, 0, 1},
    {10055, 165, 229, 2, 0, 1},
    {10056, 174, 204, 2, 0, 0},
    {10057, 159, 153, 2, 0, 1},
    {10058, 247, 248, 2, 0, 0},
    {10059, 220, 210, 2, 0, 1},
    {10060, 327, 211, 2, 0, 1},
    {10061, 246, 194, 2, 0, 0},
    {10062, 246, 95, 2, 0, 0},
    {10063, 246, 17, 2, 0, 0},
    {10065, 321, 167, 2, 0, 1},
    {10066, 331, 150, 2, 0, 0},
    {10067, 345, 111, 2, 0, 1},
    {10068, 426, 104, 2, 0, 1},
    {10069, 375, 181, 2, 0, 0},
    {10070, 411, 181, 2, 0, 0},
    {10071, 411, 211, 2, 0, 1},
    {10072, 411, 264, 2, 0, 1},
    {10073, 358, 246, 2, 0, 1},
    {10074, 437, 275, 2, 0, 0},
    {10075, 326, 268, 2, 0, 1},
    {10076, 52, 116, 3, 0, 0},
    {10077, 60, 174, 3, 0, 0},
    {10078, 83, 192, 3, 0, 0},
    {10079, 85, 276, 3, 0, 0},
    {10080, 203, 146, 3, 0, 1},
    {10081, 276, 149, 3, 0, 1},
    {10082, 317, 52, 3, 0, 1},
    {10085, 187, 261, 0, 5, 0},
    {10086, 123, 209, 0, 5, 1},
    {10088, 264, 197, 1, 5, 0},
    {10089, 248, 226, 1, 5, 0},
    {10090, 298, 253, 1, 5, 1},
    {10091, 248, 317, 1, 5, 0},
    {10093, 428, 262, 1, 5, 1},
    {10095, 336, 298, 1, 5, 1},
    {10096, 356, 300, 1, 5, 1},
    {10097, 356, 297, 1, 5, 1},
    {10098, 185, 253, 1, 5, 0},
    {10099, 74, 149, 1, 5, 0},
    {10101, 322, 26, 2, 5, 0},
    {10102, 323, 109, 2, 5, 0},
    {10104, 47, 96, 3, 5, 0},
    {10105, 87, 168, 3, 5, 0},
    {10106, 185, 152, 3, 5, 1},
    {10108, 557, 110, 2, 5, 1},
    {10109, 562, 247, 2, 5, 0},
    {10119, 280, 156, 1, 5, 0},
    {10121, 123, 209, 0, 5, 1},
    {10122, 542, 327, 2, 5, 1},
    {10123, 393, 250, 2, 5, 0},
    {10124, 195, 177, 2, 5, 1},
    {10125, 323, 109, 2, 5, 0},
    {10127, 557, 110, 1, 5, 1},
    {10129, 54, 235, 1, 5, 1},
    {10130, 55, 273, 1, 5, 1},
    {10131, 138, 261, 1, 5, 0},
    {10132, 233, 388, 0, 5, 1},
    {10133, 174, 423, 0, 5, 0},
    {10134, 249, 152, 3, 5, 1},
    {10135, 440, 121, 2, 5, 1},
};

struct EngineString {
    char *data;
    uint32_t length;
    char local[16];
    explicit EngineString(const char *s) : data(local), length(static_cast<uint32_t>(strlen(s))) {
        memcpy(local, s, length + 1);
    }
};

static uintptr_t load_ui_texture(const char *name) {
    EngineString s(name);
    return reinterpret_cast<uintptr_t(*)(EngineString*)>(0xe62ac)(&s);
}

static void draw_sub_texture(uintptr_t tex, float x, float y, float w, float h,
                             float u0, float v0, float u1, float v1, const float *rgba) {
    reinterpret_cast<void(*)(uintptr_t, float, float, float, float,
                             float, float, float, float, const float*)>(0x1067b8)(
        tex, x, y, w, h, u0, v0, u1, v1, rgba);
}

static int lookup_door_state(uintptr_t game, int door_id) {
    uintptr_t node = *reinterpret_cast<uintptr_t*>(game + 0x24);
    int guard = 0;
    while (node && ++guard < 1024) {
        int key = *reinterpret_cast<int*>(node + 0x10);
        if (key == door_id) return *reinterpret_cast<int*>(node + 0x14);
        node = *reinterpret_cast<uintptr_t*>(node + (door_id < key ? 0x8 : 0xc));
    }
    return 0;
}

} // namespace

extern "C" __attribute__((used, visibility("hidden"), target("arm"))) void draw_native_map_doors(uintptr_t ui, uintptr_t game) {
    if (!ui || !game) return;
    const int day = *reinterpret_cast<int*>(game + 0xea4);
    if (day == 6) return; // Day 6 uses day6.stx without door markers.

    const int floor = *reinterpret_cast<int*>(ui + 0x13c);
    const int scroll_x = *reinterpret_cast<int*>(ui + 0x140);
    const int scroll_y = *reinterpret_cast<int*>(ui + 0x144);
    const int want_group = (day == 5) ? 5 : 0;

    uintptr_t tex_h = 0;
    uintptr_t tex_v = 0;
    static const float kWhite[4] = {1.0f, 1.0f, 1.0f, 1.0f};

    for (const auto &d : kMapDoors) {
        if (d.floor != floor || d.group != want_group) continue;
        const int state = lookup_door_state(game, d.id);
        if (state < 1 || state > 3) continue;

        uintptr_t &tex = (d.orient == 0) ? tex_h : tex_v;
        if (!tex) tex = load_ui_texture(d.orient == 0 ? "door01" : "door02");
        if (!tex) continue;

        const int tex_w = *reinterpret_cast<int*>(tex + 4);
        const int tex_h_px = *reinterpret_cast<int*>(tex + 8);
        const int frame_w = tex_w / 3;
        if (frame_w <= 0 || tex_h_px <= 0) continue;

        const float dst_x = static_cast<float>(d.x - scroll_x);
        const float dst_y = static_cast<float>(d.y - scroll_y);
        if (dst_x + frame_w <= 0.0f || dst_x >= 320.0f || dst_y + tex_h_px <= 0.0f || dst_y >= 240.0f) continue;

        const float u0 = static_cast<float>((state - 1) * frame_w) / static_cast<float>(tex_w);
        const float u1 = static_cast<float>(state * frame_w) / static_cast<float>(tex_w);
        draw_sub_texture(tex, dst_x, dst_y, static_cast<float>(frame_w), static_cast<float>(tex_h_px),
                         u0, 0.0f, u1, 1.0f, kWhite);
    }
}

// Replaces 0xf9e88 (bl 0x106830; b 0xf97b4) inside engine.arm map renderer (0xf9640).
// Draws floor map background -> native door01/door02 markers -> resumes at 0xf97b4 (here, door_id, HUD).
static __attribute__((naked, target("arm"))) void map_bg_and_doors_hook() {
    __asm__ volatile(
        "ldr r12, 1f\n"
        "blx r12\n"
        "mov r0, r6\n"
        "mov r1, r7\n"
        "bl draw_native_map_doors\n"
        "ldr pc, 2f\n"
        ".align 2\n"
        "1: .word 0x106830\n"
        "2: .word 0xf97b4\n"
    );
}

void install_map_doors() {
    port_patch(0xf9e88, reinterpret_cast<void*>(map_bg_and_doors_hook));
    port_log("Native map door markers installed at 0xf9e88 (%u doors)", static_cast<unsigned>(sizeof(kMapDoors) / sizeof(kMapDoors[0])));
}
