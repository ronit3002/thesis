#ifndef AES_H
#define AES_H

#include <stddef.h>
#include <stdint.h>

#define AES_BLOCK_SIZE 16
#define AES_KEY_SIZE_128 16
#define AES_KEY_SIZE_192 24
#define AES_KEY_SIZE_256 32

typedef struct {
    uint8_t round_keys[240];
    int nr;
} aes_ctx_t;

aes_ctx_t *aes_init(const uint8_t *key, size_t key_len);
void aes_free(aes_ctx_t *ctx);
int aes_encrypt_block(aes_ctx_t *ctx, const uint8_t *in, uint8_t *out);
int aes_decrypt_block(aes_ctx_t *ctx, const uint8_t *in, uint8_t *out);
int aes_encrypt_cbc(aes_ctx_t *ctx, const uint8_t *iv, const uint8_t *plaintext, size_t len, uint8_t *ciphertext);
int aes_decrypt_cbc(aes_ctx_t *ctx, const uint8_t *iv, const uint8_t *ciphertext, size_t len, uint8_t *plaintext);

#endif
