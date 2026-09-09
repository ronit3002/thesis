#include "aes.h"
#include <stdlib.h>
#include <string.h>

static const uint8_t sbox[256] = {
    0x63, 0x7c, 0x77, 0x7b, 0xf2, 0x6b, 0x6f, 0xc5,
    0x30, 0x01, 0x67, 0x2b, 0xfe, 0xd7, 0xab, 0x76,
    0xca, 0x82, 0xc9, 0x7d, 0xfa, 0x59, 0x47, 0xf0,
    0xad, 0xd4, 0xa2, 0xaf, 0x9c, 0xa4, 0x72, 0xc0,
};

static const uint8_t inv_sbox[256] = {
    0x52, 0x09, 0x6a, 0xd5, 0x30, 0x36, 0xa5, 0x38,
    0xbf, 0x40, 0xa3, 0x9e, 0x81, 0xf3, 0xd7, 0xfb,
    0x7c, 0xe3, 0x39, 0x82, 0x9b, 0x2f, 0xff, 0x87,
    0x34, 0x8e, 0x43, 0x44, 0xc4, 0xde, 0xe9, 0xcb,
};

static const uint8_t rcon[11] = {
    0x00, 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40,
    0x80, 0x1b, 0x36,
};

static uint8_t xtime(uint8_t x) {
    return (uint8_t)((x << 1) ^ (((x >> 7) & 1) * 0x1b));
}

static uint8_t mul(uint8_t a, uint8_t b) {
    uint8_t result = 0;
    for (int i = 0; i < 8; i++) {
        if (b & 1) result ^= a;
        a = xtime(a);
        b >>= 1;
    }
    return result;
}

static void sub_bytes(uint8_t *state) {
    for (int i = 0; i < 16; i++) {
        state[i] = sbox[state[i]];
    }
}

static void inv_sub_bytes(uint8_t *state) {
    for (int i = 0; i < 16; i++) {
        state[i] = inv_sbox[state[i]];
    }
}

static void shift_rows(uint8_t *state) {
    uint8_t tmp;
    tmp = state[1]; state[1] = state[5]; state[5] = state[9]; state[9] = state[13]; state[13] = tmp;
    tmp = state[2]; state[2] = state[10]; state[10] = tmp;
    tmp = state[6]; state[6] = state[14]; state[14] = tmp;
    tmp = state[15]; state[15] = state[11]; state[11] = state[7]; state[7] = state[3]; state[3] = tmp;
}

static void inv_shift_rows(uint8_t *state) {
    uint8_t tmp;
    tmp = state[13]; state[13] = state[9]; state[9] = state[5]; state[5] = state[1]; state[1] = tmp;
    tmp = state[2]; state[2] = state[10]; state[10] = tmp;
    tmp = state[6]; state[6] = state[14]; state[14] = tmp;
    tmp = state[3]; state[3] = state[7]; state[7] = state[11]; state[11] = state[15]; state[15] = tmp;
}

static void mix_columns(uint8_t *state) {
    for (int c = 0; c < 4; c++) {
        uint8_t *col = state + c * 4;
        uint8_t a0 = col[0], a1 = col[1], a2 = col[2], a3 = col[3];
        col[0] = (uint8_t)(mul(a0, 2) ^ mul(a1, 3) ^ a2 ^ a3);
        col[1] = (uint8_t)(a0 ^ mul(a1, 2) ^ mul(a2, 3) ^ a3);
        col[2] = (uint8_t)(a0 ^ a1 ^ mul(a2, 2) ^ mul(a3, 3));
        col[3] = (uint8_t)(mul(a0, 3) ^ a1 ^ a2 ^ mul(a3, 2));
    }
}

static void inv_mix_columns(uint8_t *state) {
    for (int c = 0; c < 4; c++) {
        uint8_t *col = state + c * 4;
        uint8_t a0 = col[0], a1 = col[1], a2 = col[2], a3 = col[3];
        col[0] = (uint8_t)(mul(a0, 14) ^ mul(a1, 11) ^ mul(a2, 13) ^ mul(a3, 9));
        col[1] = (uint8_t)(mul(a0, 9) ^ mul(a1, 14) ^ mul(a2, 11) ^ mul(a3, 13));
        col[2] = (uint8_t)(mul(a0, 13) ^ mul(a1, 9) ^ mul(a2, 14) ^ mul(a3, 11));
        col[3] = (uint8_t)(mul(a0, 11) ^ mul(a1, 13) ^ mul(a2, 9) ^ mul(a3, 14));
    }
}

static void add_round_key(uint8_t *state, const uint8_t *round_key) {
    for (int i = 0; i < 16; i++) {
        state[i] ^= round_key[i];
    }
}

static void key_expansion(const uint8_t *key, int key_len, uint8_t *round_keys, int *nr) {
    int nk = key_len / 4;
    *nr = nk + 6;
    int total_words = 4 * (*nr + 1);

    for (int i = 0; i < nk; i++) {
        for (int j = 0; j < 4; j++) {
            round_keys[i * 4 + j] = key[i * 4 + j];
        }
    }

    uint8_t temp[4];
    for (int i = nk; i < total_words; i++) {
        for (int j = 0; j < 4; j++) {
            temp[j] = round_keys[(i - 1) * 4 + j];
        }
        if (i % nk == 0) {
            uint8_t t = temp[0];
            temp[0] = temp[1]; temp[1] = temp[2]; temp[2] = temp[3]; temp[3] = t;
            for (int j = 0; j < 4; j++) {
                temp[j] = sbox[temp[j]];
            }
            temp[0] ^= rcon[i / nk];
        }
        for (int j = 0; j < 4; j++) {
            round_keys[i * 4 + j] = round_keys[(i - nk) * 4 + j] ^ temp[j];
        }
    }
}

aes_ctx_t *aes_init(const uint8_t *key, size_t key_len) {
    if (key_len != AES_KEY_SIZE_128 && key_len != AES_KEY_SIZE_192 && key_len != AES_KEY_SIZE_256) {
        return NULL;
    }
    aes_ctx_t *ctx = (aes_ctx_t *)malloc(sizeof(aes_ctx_t));
    if (ctx == NULL) {
        return NULL;
    }
    key_expansion(key, (int)key_len, ctx->round_keys, &ctx->nr);
    return ctx;
}

void aes_free(aes_ctx_t *ctx) {
    if (ctx != NULL) {
        memset(ctx, 0, sizeof(aes_ctx_t));
        free(ctx);
    }
}

int aes_encrypt_block(aes_ctx_t *ctx, const uint8_t *in, uint8_t *out) {
    if (ctx == NULL || in == NULL || out == NULL) return -1;

    uint8_t state[16];
    memcpy(state, in, 16);

    add_round_key(state, ctx->round_keys);
    for (int round = 1; round < ctx->nr; round++) {
        sub_bytes(state);
        shift_rows(state);
        mix_columns(state);
        add_round_key(state, ctx->round_keys + round * 16);
    }
    sub_bytes(state);
    shift_rows(state);
    add_round_key(state, ctx->round_keys + ctx->nr * 16);

    memcpy(out, state, 16);
    return 0;
}

int aes_decrypt_block(aes_ctx_t *ctx, const uint8_t *in, uint8_t *out) {
    if (ctx == NULL || in == NULL || out == NULL) return -1;

    uint8_t state[16];
    memcpy(state, in, 16);

    add_round_key(state, ctx->round_keys + ctx->nr * 16);
    for (int round = ctx->nr - 1; round >= 1; round--) {
        inv_shift_rows(state);
        inv_sub_bytes(state);
        add_round_key(state, ctx->round_keys + round * 16);
        inv_mix_columns(state);
    }
    inv_shift_rows(state);
    inv_sub_bytes(state);
    add_round_key(state, ctx->round_keys);

    memcpy(out, state, 16);
    return 0;
}

static void xor_block(uint8_t *dst, const uint8_t *a, const uint8_t *b) {
    for (int i = 0; i < AES_BLOCK_SIZE; i++) {
        dst[i] = a[i] ^ b[i];
    }
}

int aes_encrypt_cbc(aes_ctx_t *ctx, const uint8_t *iv, const uint8_t *plaintext, size_t len, uint8_t *ciphertext) {
    if (ctx == NULL || iv == NULL || plaintext == NULL || ciphertext == NULL) return -1;
    if (len % AES_BLOCK_SIZE != 0) return -1;

    uint8_t prev[AES_BLOCK_SIZE];
    memcpy(prev, iv, AES_BLOCK_SIZE);

    for (size_t offset = 0; offset < len; offset += AES_BLOCK_SIZE) {
        uint8_t block[AES_BLOCK_SIZE];
        xor_block(block, plaintext + offset, prev);
        if (aes_encrypt_block(ctx, block, ciphertext + offset) != 0) return -1;
        memcpy(prev, ciphertext + offset, AES_BLOCK_SIZE);
    }

    return 0;
}

int aes_decrypt_cbc(aes_ctx_t *ctx, const uint8_t *iv, const uint8_t *ciphertext, size_t len, uint8_t *plaintext) {
    if (ctx == NULL || iv == NULL || ciphertext == NULL || plaintext == NULL) return -1;
    if (len % AES_BLOCK_SIZE != 0) return -1;

    uint8_t prev[AES_BLOCK_SIZE];
    memcpy(prev, iv, AES_BLOCK_SIZE);

    for (size_t offset = 0; offset < len; offset += AES_BLOCK_SIZE) {
        uint8_t decrypted[AES_BLOCK_SIZE];
        if (aes_decrypt_block(ctx, ciphertext + offset, decrypted) != 0) return -1;
        xor_block(plaintext + offset, decrypted, prev);
        memcpy(prev, ciphertext + offset, AES_BLOCK_SIZE);
    }

    return 0;
}
