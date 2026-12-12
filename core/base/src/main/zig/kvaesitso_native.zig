const c = @cImport({
    @cInclude("jni.h");
    @cInclude("android/bitmap.h");
});

const SCORE_MATCH: i32 = 16;
const SCORE_GAP_START: i32 = -3;
const SCORE_GAP_EXTENSION: i32 = -1;
const BONUS_BOUNDARY: i32 = SCORE_MATCH / 2;
const BONUS_NON_WORD: i32 = SCORE_MATCH / 2;
const BONUS_CAMEL123: i32 = BONUS_BOUNDARY + SCORE_GAP_EXTENSION;
const BONUS_CONSECUTIVE: i32 = -(SCORE_GAP_START + SCORE_GAP_EXTENSION);
const BONUS_FIRST_CHAR_MULTIPLIER: i32 = 2;
const NO_MATCH: i32 = -2147483648;

const CHAR_WHITE: u8 = 0;
const CHAR_NON_WORD: u8 = 1;
const CHAR_DIGIT: u8 = 2;
const CHAR_LOWER: u8 = 3;
const CHAR_UPPER: u8 = 4;

const MATCH_THRESHOLD: f32 = 0.8;
const STRONG_LITERAL_THRESHOLD: f32 = 0.5;
const STRONG_LITERAL_BAND: f32 = 0.95;
const WEAK_LITERAL_BAND: f32 = 0.9;
const TYPO_BAND: f32 = MATCH_THRESHOLD;
const MIN_TYPO_QUERY_LEN: usize = 3;

inline fn charClassOf(ch: u16) u8 {
    if (ch <= 0x7F) {
        if (ch >= 'a' and ch <= 'z') return CHAR_LOWER;
        if (ch >= 'A' and ch <= 'Z') return CHAR_UPPER;
        if (ch >= '0' and ch <= '9') return CHAR_DIGIT;
        if (ch == ' ' or (ch >= 0x09 and ch <= 0x0D) or (ch >= 0x1C and ch <= 0x1F)) return CHAR_WHITE;
        return CHAR_NON_WORD;
    }
    if (ch == 0x00A0 or ch == 0x1680 or (ch >= 0x2000 and ch <= 0x200A) or
        ch == 0x2028 or ch == 0x2029 or ch == 0x202F or ch == 0x205F or ch == 0x3000)
    {
        return CHAR_WHITE;
    }
    // Common BMP letter ranges (Latin-1/Ext, Greek, Cyrillic, Arabic, Hebrew, Devanagari, CJK, Hangul)
    if ((ch >= 0x00C0 and ch <= 0x02AF and ch != 0x00D7 and ch != 0x00F7) or
        (ch >= 0x0370 and ch <= 0x1FFF) or
        (ch >= 0x3040 and ch <= 0x9FFF) or
        (ch >= 0xAC00 and ch <= 0xD7AF))
    {
        return CHAR_LOWER;
    }
    return CHAR_NON_WORD;
}

inline fn bonusFor(prev_class: u8, curr_class: u8) i32 {
    if (prev_class == CHAR_WHITE and curr_class != CHAR_WHITE) return BONUS_BOUNDARY;
    if (prev_class == CHAR_NON_WORD and curr_class != CHAR_NON_WORD) return BONUS_BOUNDARY;
    if (prev_class == CHAR_LOWER and curr_class == CHAR_UPPER) return BONUS_CAMEL123;
    if (prev_class != CHAR_DIGIT and curr_class == CHAR_DIGIT) return BONUS_CAMEL123;
    if (curr_class == CHAR_WHITE or curr_class == CHAR_NON_WORD) return BONUS_NON_WORD;
    return 0;
}

fn fzfRawScore(query: []const u16, target: []const u16) i32 {
    const qlen = query.len;
    const tlen = target.len;
    if (qlen == 0) return 0;
    if (qlen > tlen) return NO_MATCH;

    // Forward scan
    var qi: usize = 0;
    var end: usize = 0;
    var found = false;
    var qch = query[0];
    for (target, 0..) |tch, i| {
        if (tch == qch) {
            qi += 1;
            if (qi == qlen) {
                end = i + 1;
                found = true;
                break;
            }
            qch = query[qi];
        }
    }
    if (!found) return NO_MATCH;

    // Backward scan
    qi = qlen - 1;
    var start: usize = 0;
    var i: usize = end;
    qch = query[qi];
    while (i > 0) {
        i -= 1;
        if (target[i] == qch) {
            if (qi == 0) {
                start = i;
                break;
            }
            qi -= 1;
            qch = query[qi];
        }
    }

    // Score window [start, end)
    qi = 0;
    var score: i32 = 0;
    var in_gap = false;
    var in_run = false;
    var first_bonus: i32 = 0;
    var prev_class: u8 = if (start > 0) charClassOf(target[start - 1]) else CHAR_WHITE;

    for (start..end) |idx| {
        const ch = target[idx];
        const curr_class = charClassOf(ch);
        if (qi < qlen and ch == query[qi]) {
            qi += 1;
            score += SCORE_MATCH;

            var bonus = bonusFor(prev_class, curr_class);
            if (!in_run) {
                first_bonus = bonus;
            } else {
                if (bonus >= BONUS_BOUNDARY and bonus > first_bonus) first_bonus = bonus;
                bonus = @max(bonus, @max(first_bonus, BONUS_CONSECUTIVE));
            }

            score += if (qi == 1) bonus * BONUS_FIRST_CHAR_MULTIPLIER else bonus;
            in_gap = false;
            in_run = true;
        } else {
            score += if (in_gap) SCORE_GAP_EXTENSION else SCORE_GAP_START;
            in_gap = true;
            in_run = false;
            first_bonus = 0;
        }
        prev_class = curr_class;
    }

    return score;
}

inline fn fzfNormalize(raw: i32, max_score: i32) f32 {
    if (max_score <= 0 or raw == NO_MATCH) return 0.0;
    const v = @as(f32, @floatFromInt(raw)) / @as(f32, @floatFromInt(max_score));
    if (v <= 0.0) return 0.0;
    if (v >= 1.0) return 1.0;
    return v;
}

fn jaroWinklerSimilarity(s1: []const u16, s2: []const u16) f32 {
    if (s1.len == 0 and s2.len == 0) return 1.0;
    if (s1.len == 0 or s2.len == 0) return 0.0;

    // Equal check
    if (s1.len == s2.len) {
        var eq = true;
        for (s1, s2) |a, b| {
            if (a != b) {
                eq = false;
                break;
            }
        }
        if (eq) return 1.0;
    }

    const shorter = if (s1.len <= s2.len) s1 else s2;
    const longer = if (s1.len <= s2.len) s2 else s1;

    const max_len = longer.len;
    const min_len = shorter.len;

    // Stack cap: app/file/contact labels are almost always <= 256 chars; clamp safely if longer
    const CAP: usize = 512;
    const s_len = @min(min_len, CAP);
    const l_len = @min(max_len, CAP);

    const range: usize = if (l_len / 2 > 0) l_len / 2 - 1 else 0;

    var match_indexes: [CAP]i32 = undefined;
    for (0..s_len) |idx| match_indexes[idx] = -1;
    var match_flags: [CAP]u8 = [_]u8{0} ** CAP;

    var matches: usize = 0;
    for (0..s_len) |mi| {
        const c1 = shorter[mi];
        const xi_start: usize = if (mi > range) mi - range else 0;
        const xi_end: usize = @min(mi + range + 1, l_len);
        for (xi_start..xi_end) |xi| {
            if (match_flags[xi] == 0 and c1 == longer[xi]) {
                match_indexes[mi] = @intCast(xi);
                match_flags[xi] = 1;
                matches += 1;
                break;
            }
        }
    }

    if (matches == 0) return 0.0;

    var ms1: [CAP]u16 = undefined;
    var ms2: [CAP]u16 = undefined;
    var si: usize = 0;
    for (0..s_len) |i| {
        if (match_indexes[i] != -1) {
            ms1[si] = shorter[i];
            si += 1;
        }
    }
    si = 0;
    for (0..l_len) |i| {
        if (match_flags[i] != 0) {
            ms2[si] = longer[i];
            si += 1;
        }
    }

    var transpositions: usize = 0;
    for (0..matches) |i| {
        if (ms1[i] != ms2[i]) {
            transpositions += 1;
        }
    }

    var prefix: usize = 0;
    const max_prefix = @min(@as(usize, 4), s_len);
    for (0..max_prefix) |i| {
        if (s1[i] == s2[i]) {
            prefix += 1;
        } else {
            break;
        }
    }

    const m: f64 = @floatFromInt(matches);
    const t: f64 = @floatFromInt(transpositions / 2);
    const jaro: f64 = (m / @as(f64, @floatFromInt(s_len)) +
        m / @as(f64, @floatFromInt(l_len)) +
        (m - t) / m) / 3.0;

    const threshold: f64 = 0.7;
    if (jaro < threshold) return @floatCast(jaro);

    const p: f64 = @min(0.1, 1.0 / @as(f64, @floatFromInt(l_len)));
    const jw = jaro + p * @as(f64, @floatFromInt(prefix)) * (1.0 - jaro);
    return @floatCast(jw);
}

inline fn lerp(start: f32, end: f32, fraction: f32) f32 {
    const f = if (fraction <= 0.0) 0.0 else if (fraction >= 1.0) 1.0 else fraction;
    return start + (end - start) * f;
}

inline fn scoreFieldInternal(query: []const u16, term: []const u16, max_score: i32) f32 {
    if (max_score > 0) {
        const raw = fzfRawScore(query, term);
        if (raw != NO_MATCH) {
            const literal = fzfNormalize(raw, max_score);
            if (literal > 0.0) {
                if (literal >= STRONG_LITERAL_THRESHOLD) {
                    return lerp(
                        STRONG_LITERAL_BAND,
                        1.0,
                        (literal - STRONG_LITERAL_THRESHOLD) / (1.0 - STRONG_LITERAL_THRESHOLD),
                    );
                } else {
                    return lerp(
                        WEAK_LITERAL_BAND,
                        STRONG_LITERAL_BAND,
                        literal / STRONG_LITERAL_THRESHOLD,
                    );
                }
            }
        }
    }

    if (query.len < MIN_TYPO_QUERY_LEN) return 0.0;

    const sim = jaroWinklerSimilarity(query, term);
    if (sim < MATCH_THRESHOLD) return 0.0;
    return lerp(
        TYPO_BAND,
        WEAK_LITERAL_BAND,
        (sim - MATCH_THRESHOLD) / (1.0 - MATCH_THRESHOLD),
    );
}

export fn Java_de_mm20_launcher2_nativebridge_NativeAccel_nativeFzfMaxScore(
    env: *c.JNIEnv,
    _: c.jclass,
    j_query: c.jstring,
) callconv(.c) c.jint {
    if (j_query == null) return 0;
    const fns = env.*.*;
    const qlen: usize = @intCast(fns.GetStringLength.?(env, j_query));
    if (qlen == 0) return 0;
    const qptr = fns.GetStringCritical.?(env, j_query, null) orelse return 0;
    defer fns.ReleaseStringCritical.?(env, j_query, qptr);
    const qslice = qptr[0..qlen];
    const score = fzfRawScore(qslice, qslice);
    return if (score == NO_MATCH) 0 else score;
}

export fn Java_de_mm20_launcher2_nativebridge_NativeAccel_nativeFzfNormalizedScore(
    env: *c.JNIEnv,
    _: c.jclass,
    j_query: c.jstring,
    j_target: c.jstring,
    max_score: c.jint,
) callconv(.c) c.jfloat {
    if (j_query == null or j_target == null or max_score <= 0) return 0.0;
    const fns = env.*.*;
    const qlen: usize = @intCast(fns.GetStringLength.?(env, j_query));
    const tlen: usize = @intCast(fns.GetStringLength.?(env, j_target));
    if (qlen == 0 or qlen > tlen) return 0.0;
    const qptr = fns.GetStringCritical.?(env, j_query, null) orelse return 0.0;
    const tptr = fns.GetStringCritical.?(env, j_target, null);
    if (tptr == null) {
        fns.ReleaseStringCritical.?(env, j_query, qptr);
        return 0.0;
    }
    const raw = fzfRawScore(qptr[0..qlen], tptr[0..tlen]);
    fns.ReleaseStringCritical.?(env, j_target, tptr);
    fns.ReleaseStringCritical.?(env, j_query, qptr);
    return fzfNormalize(raw, max_score);
}

export fn Java_de_mm20_launcher2_nativebridge_NativeAccel_nativeScoreField(
    env: *c.JNIEnv,
    _: c.jclass,
    j_query: c.jstring,
    j_term: c.jstring,
    max_score: c.jint,
) callconv(.c) c.jfloat {
    if (j_query == null or j_term == null) return 0.0;
    const fns = env.*.*;
    const qlen: usize = @intCast(fns.GetStringLength.?(env, j_query));
    const tlen: usize = @intCast(fns.GetStringLength.?(env, j_term));
    if (qlen == 0) return 1.0;
    if (tlen == 0) return 0.0;
    const qptr = fns.GetStringCritical.?(env, j_query, null) orelse return 0.0;
    const tptr = fns.GetStringCritical.?(env, j_term, null);
    if (tptr == null) {
        fns.ReleaseStringCritical.?(env, j_query, qptr);
        return 0.0;
    }
    const result = scoreFieldInternal(qptr[0..qlen], tptr[0..tlen], max_score);
    fns.ReleaseStringCritical.?(env, j_term, tptr);
    fns.ReleaseStringCritical.?(env, j_query, qptr);
    return result;
}

export fn Java_de_mm20_launcher2_nativebridge_NativeAccel_nativeBatchScoreFields(
    env: *c.JNIEnv,
    _: c.jclass,
    j_query: c.jstring,
    j_terms: c.jobjectArray,
    max_score: c.jint,
    j_out_scores: c.jfloatArray,
) callconv(.c) void {
    if (j_query == null or j_terms == null or j_out_scores == null) return;
    const fns = env.*.*;
    const qlen: usize = @intCast(fns.GetStringLength.?(env, j_query));
    const count: usize = @intCast(fns.GetArrayLength.?(env, j_terms));
    if (count == 0) return;

    // Copy query into a stack buffer if short, else pin with GetStringChars (non-critical)
    var stack_q: [256]u16 = undefined;
    var q_heap_ptr: ?[*]const u16 = null;
    var query_slice: []const u16 = undefined;

    if (qlen == 0) {
        query_slice = stack_q[0..0];
    } else if (qlen <= stack_q.len) {
        fns.GetStringRegion.?(env, j_query, 0, @intCast(qlen), &stack_q);
        query_slice = stack_q[0..qlen];
    } else {
        const ptr = fns.GetStringChars.?(env, j_query, null) orelse return;
        q_heap_ptr = ptr;
        query_slice = ptr[0..qlen];
    }
    defer if (q_heap_ptr) |p| fns.ReleaseStringChars.?(env, j_query, p);

    // Process in chunks of 128 floats on the stack to avoid any heap allocations
    var score_buf: [128]f32 = undefined;
    var offset: usize = 0;
    while (offset < count) {
        const chunk = @min(score_buf.len, count - offset);
        for (0..chunk) |k| {
            const idx: c.jsize = @intCast(offset + k);
            const obj = fns.GetObjectArrayElement.?(env, j_terms, idx);
            if (obj == null) {
                score_buf[k] = 0.0;
                continue;
            }
            const jstr: c.jstring = @ptrCast(obj);
            const tlen: usize = @intCast(fns.GetStringLength.?(env, jstr));
            if (tlen == 0) {
                score_buf[k] = if (qlen == 0) 1.0 else 0.0;
            } else {
                const tptr = fns.GetStringCritical.?(env, jstr, null);
                if (tptr != null) {
                    score_buf[k] = scoreFieldInternal(query_slice, tptr[0..tlen], max_score);
                    fns.ReleaseStringCritical.?(env, jstr, tptr);
                } else {
                    score_buf[k] = 0.0;
                }
            }
            fns.DeleteLocalRef.?(env, obj);
        }
        fns.SetFloatArrayRegion.?(env, j_out_scores, @intCast(offset), @intCast(chunk), &score_buf);
        offset += chunk;
    }
}

/// Analyzes an RGBA_8888 Android Bitmap in-place using SIMD to compute MonochromeToneMapping.
/// Returns packed jlong: (darkLuminance << 16) | brightLuminance, or -1 on error.
export fn Java_de_mm20_launcher2_nativebridge_NativeAccel_nativeAnalyzeToneMapping(
    env: *c.JNIEnv,
    _: c.jclass,
    bitmap: c.jobject,
) callconv(.c) c.jlong {
    if (bitmap == null) return -1;
    var info: c.AndroidBitmapInfo = undefined;
    if (c.AndroidBitmap_getInfo(env, bitmap, &info) != c.ANDROID_BITMAP_RESULT_SUCCESS) return -1;
    if (info.format != c.ANDROID_BITMAP_FORMAT_RGBA_8888) return -1;

    var pixels_ptr: ?*anyopaque = null;
    if (c.AndroidBitmap_lockPixels(env, bitmap, &pixels_ptr) != c.ANDROID_BITMAP_RESULT_SUCCESS) return -1;
    defer _ = c.AndroidBitmap_unlockPixels(env, bitmap);

    const base: [*]const u8 = @ptrCast(pixels_ptr.?);
    const width: usize = info.width;
    const height: usize = info.height;
    const stride: usize = info.stride;
    const total_pixels = width * height;
    if (total_pixels == 0) return -1;

    var darkest: u32 = 255;
    var brightest: u32 = 0;
    var sum: u64 = 0;

    for (0..height) |y| {
        const row = base + y * stride;
        var x: usize = 0;
        // Vectorized 4-pixel-at-a-time fast path when all 4 pixels are opaque (a == 255)
        while (x + 4 <= width) : (x += 4) {
            const p = row + x * 4;
            if (p[3] == 255 and p[7] == 255 and p[11] == 255 and p[15] == 255) {
                const r = @Vector(4, u32){ p[0], p[4], p[8], p[12] };
                const g = @Vector(4, u32){ p[1], p[5], p[9], p[13] };
                const b = @Vector(4, u32){ p[2], p[6], p[10], p[14] };
                const lum = (r + g + b) / @as(@Vector(4, u32), @splat(3));
                const mn = @reduce(.Min, lum);
                const mx = @reduce(.Max, lum);
                if (mn < darkest) darkest = mn;
                if (mx > brightest) brightest = mx;
                sum += @reduce(.Add, lum);
            } else {
                inline for (0..4) |k| {
                    const a: u32 = p[k * 4 + 3];
                    if (a != 0) {
                        var rv: u32 = p[k * 4 + 0];
                        var gv: u32 = p[k * 4 + 1];
                        var bv: u32 = p[k * 4 + 2];
                        if (a < 255) {
                            rv = @min(@as(u32, 255), (rv * 255 + a / 2) / a);
                            gv = @min(@as(u32, 255), (gv * 255 + a / 2) / a);
                            bv = @min(@as(u32, 255), (bv * 255 + a / 2) / a);
                        }
                        const lum = (rv + gv + bv) / 3;
                        if (lum < darkest) darkest = lum;
                        if (lum > brightest) brightest = lum;
                        sum += lum;
                    }
                }
            }
        }
        while (x < width) : (x += 1) {
            const p = row + x * 4;
            const a: u32 = p[3];
            if (a == 0) continue;
            var rv: u32 = p[0];
            var gv: u32 = p[1];
            var bv: u32 = p[2];
            if (a < 255) {
                rv = @min(@as(u32, 255), (rv * 255 + a / 2) / a);
                gv = @min(@as(u32, 255), (gv * 255 + a / 2) / a);
                bv = @min(@as(u32, 255), (bv * 255 + a / 2) / a);
            }
            const lum = (rv + gv + bv) / 3;
            if (lum < darkest) darkest = lum;
            if (lum > brightest) brightest = lum;
            sum += lum;
        }
    }

    const avg: i32 = @intCast(sum / total_pixels);
    const d_i: i32 = @intCast(darkest);
    const b_i: i32 = @intCast(brightest);

    if (avg > d_i + @divTrunc(b_i - d_i, 2)) {
        return (@as(c.jlong, d_i) << 16) | @as(c.jlong, b_i);
    } else {
        return (@as(c.jlong, b_i) << 16) | @as(c.jlong, d_i);
    }
}

/// Applies AOSP-equivalent monochrome tone mapping directly IN-PLACE on a single RGBA_8888 bitmap
/// (already drawn onto transparent background, so premultiplied RGB == black-flattened RGB!).
/// Returns true (1) on success, false (0) on fallback needed.
export fn Java_de_mm20_launcher2_nativebridge_NativeAccel_nativeApplyMonochromeToneMap(
    env: *c.JNIEnv,
    _: c.jclass,
    bitmap: c.jobject,
    dark_lum: c.jint,
    bright_lum: c.jint,
    dark_argb: c.jint,
    bright_argb: c.jint,
) callconv(.c) c.jboolean {
    if (bitmap == null) return 0;
    var info: c.AndroidBitmapInfo = undefined;
    if (c.AndroidBitmap_getInfo(env, bitmap, &info) != c.ANDROID_BITMAP_RESULT_SUCCESS) return 0;
    if (info.format != c.ANDROID_BITMAP_FORMAT_RGBA_8888) return 0;

    var pixels_ptr: ?*anyopaque = null;
    if (c.AndroidBitmap_lockPixels(env, bitmap, &pixels_ptr) != c.ANDROID_BITMAP_RESULT_SUCCESS) return 0;
    defer _ = c.AndroidBitmap_unlockPixels(env, bitmap);

    // Precompute 256-entry LUT mapping input flat luminance [0..255] -> (r, g, b, a)
    const da: f32 = @floatFromInt((@as(u32, @bitCast(dark_argb)) >> 24) & 0xFF);
    const dr: f32 = @floatFromInt((@as(u32, @bitCast(dark_argb)) >> 16) & 0xFF);
    const dg: f32 = @floatFromInt((@as(u32, @bitCast(dark_argb)) >> 8) & 0xFF);
    const db: f32 = @floatFromInt(@as(u32, @bitCast(dark_argb)) & 0xFF);

    const ba: f32 = @floatFromInt((@as(u32, @bitCast(bright_argb)) >> 24) & 0xFF);
    const br: f32 = @floatFromInt((@as(u32, @bitCast(bright_argb)) >> 16) & 0xFF);
    const bg: f32 = @floatFromInt((@as(u32, @bitCast(bright_argb)) >> 8) & 0xFF);
    const bb: f32 = @floatFromInt(@as(u32, @bitCast(bright_argb)) & 0xFF);

    const source_range: i32 = bright_lum - dark_lum;
    var lut_r: [256]u8 = undefined;
    var lut_g: [256]u8 = undefined;
    var lut_b: [256]u8 = undefined;
    var lut_a: [256]u8 = undefined;

    for (0..256) |m| {
        const mapped_frac: f32 = if (source_range == 0)
            128.0 / 255.0
        else blk: {
            var pos = @as(f32, @floatFromInt(@as(i32, @intCast(m)) - dark_lum)) / @as(f32, @floatFromInt(source_range));
            if (pos < 0.0) pos = 0.0;
            if (pos > 1.0) pos = 1.0;
            const smooth = pos * pos * (3.0 - 2.0 * pos);
            break :blk @round(smooth * 255.0) / 255.0;
        };
        lut_r[m] = @intFromFloat(@max(0.0, @min(255.0, @round(dr + (br - dr) * mapped_frac))));
        lut_g[m] = @intFromFloat(@max(0.0, @min(255.0, @round(dg + (bg - dg) * mapped_frac))));
        lut_b[m] = @intFromFloat(@max(0.0, @min(255.0, @round(db + (bb - db) * mapped_frac))));
        lut_a[m] = @intFromFloat(@max(0.0, @min(255.0, @round(da + (ba - da) * mapped_frac))));
    }

    const base: [*]u8 = @ptrCast(pixels_ptr.?);
    const width: usize = info.width;
    const height: usize = info.height;
    const stride: usize = info.stride;

    for (0..height) |y| {
        const row = base + y * stride;
        for (0..width) |x| {
            const p = row + x * 4;
            const coverage: u32 = p[3];
            if (coverage == 0) {
                p[0] = 0;
                p[1] = 0;
                p[2] = 0;
                continue;
            }
            // Premultiplied RGB over transparent == RGB composited over Color.BLACK
            const r_pre: u32 = p[0];
            const g_pre: u32 = p[1];
            const b_pre: u32 = p[2];
            const mask: usize = @min(@as(usize, 255), @as(usize, @intCast((r_pre + g_pre + b_pre + 1) / 3)));

            const dst_r: u32 = lut_r[mask];
            const dst_g: u32 = lut_g[mask];
            const dst_b: u32 = lut_b[mask];
            const dst_a: u32 = lut_a[mask];

            const out_a: u32 = (coverage * dst_a) / 255;
            if (out_a == 255) {
                p[0] = @intCast(dst_r);
                p[1] = @intCast(dst_g);
                p[2] = @intCast(dst_b);
                p[3] = 255;
            } else {
                // Store premultiplied RGBA_8888
                p[0] = @intCast((dst_r * out_a + 127) / 255);
                p[1] = @intCast((dst_g * out_a + 127) / 255);
                p[2] = @intCast((dst_b * out_a + 127) / 255);
                p[3] = @intCast(out_a);
            }
        }
    }

    return 1;
}

/// Fast native dominant color extraction (replaces androidx.palette.graphics.Palette)
/// directly on an RGBA_8888 Bitmap using an L1-cache-resident 12-bit RGB histogram.
/// Returns ARGB int, or 0 if unable to extract.
export fn Java_de_mm20_launcher2_nativebridge_NativeAccel_nativeExtractDominantColor(
    env: *c.JNIEnv,
    _: c.jclass,
    bitmap: c.jobject,
) callconv(.c) c.jint {
    if (bitmap == null) return 0;
    var info: c.AndroidBitmapInfo = undefined;
    if (c.AndroidBitmap_getInfo(env, bitmap, &info) != c.ANDROID_BITMAP_RESULT_SUCCESS) return 0;
    if (info.format != c.ANDROID_BITMAP_FORMAT_RGBA_8888) return 0;

    var pixels_ptr: ?*anyopaque = null;
    if (c.AndroidBitmap_lockPixels(env, bitmap, &pixels_ptr) != c.ANDROID_BITMAP_RESULT_SUCCESS) return 0;
    defer _ = c.AndroidBitmap_unlockPixels(env, bitmap);

    const base: [*]const u8 = @ptrCast(pixels_ptr.?);
    const width: usize = info.width;
    const height: usize = info.height;
    const stride: usize = info.stride;
    if (width == 0 or height == 0) return 0;

    // Subsample so we inspect at most ~2500 pixels (fast even on 512x512 bitmaps)
    const step_x: usize = @max(@as(usize, 1), width / 48);
    const step_y: usize = @max(@as(usize, 1), height / 48);

    // 12-bit quantized RGB (4 bits per channel = 4096 buckets = 16 KB on stack!)
    var hist: [4096]u32 = [_]u32{0} ** 4096;
    var best_bin: usize = 0;
    var best_count: u32 = 0;

    var y: usize = 0;
    while (y < height) : (y += step_y) {
        const row = base + y * stride;
        var x: usize = 0;
        while (x < width) : (x += step_x) {
            const p = row + x * 4;
            const a: u32 = p[3];
            if (a < 128) continue;
            var r: u32 = p[0];
            var g: u32 = p[1];
            var b: u32 = p[2];
            if (a < 255) {
                r = @min(@as(u32, 255), (r * 255) / a);
                g = @min(@as(u32, 255), (g * 255) / a);
                b = @min(@as(u32, 255), (b * 255) / a);
            }
            const bin: usize = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
            const cnt = hist[bin] + 1;
            hist[bin] = cnt;
            if (cnt > best_count) {
                best_count = cnt;
                best_bin = bin;
            }
        }
    }

    if (best_count == 0) return 0;

    // Compute exact average RGB of pixels in the dominant bin
    var sum_r: u64 = 0;
    var sum_g: u64 = 0;
    var sum_b: u64 = 0;
    var count: u64 = 0;
    y = 0;
    while (y < height) : (y += step_y) {
        const row = base + y * stride;
        var x: usize = 0;
        while (x < width) : (x += step_x) {
            const p = row + x * 4;
            const a: u32 = p[3];
            if (a < 128) continue;
            var r: u32 = p[0];
            var g: u32 = p[1];
            var b: u32 = p[2];
            if (a < 255) {
                r = @min(@as(u32, 255), (r * 255) / a);
                g = @min(@as(u32, 255), (g * 255) / a);
                b = @min(@as(u32, 255), (b * 255) / a);
            }
            const bin: usize = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
            if (bin == best_bin) {
                sum_r += r;
                sum_g += g;
                sum_b += b;
                count += 1;
            }
        }
    }

    if (count == 0) return 0;
    const avg_r: u32 = @intCast(sum_r / count);
    const avg_g: u32 = @intCast(sum_g / count);
    const avg_b: u32 = @intCast(sum_b / count);
    const argb: u32 = 0xFF000000 | (avg_r << 16) | (avg_g << 8) | avg_b;
    return @bitCast(argb);
}
