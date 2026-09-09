#include "aes.h"
#include <stdio.h>
#include <string.h>

static void print_hex(const char *label, const uint8_t *data, size_t len) {
    printf("%s: ", label);
    for (size_t i = 0; i < len; i++) {
        printf("%02x", data[i]);
    }
    printf("\n");
}

static void send_via_network(const uint8_t *data, size_t len) {
    (void)data;
    (void)len;
}

int main(void) {
    const uint8_t key[16] = {
        0x2b, 0x7e, 0x15, 0x16, 0x28, 0xae, 0xd2, 0xa6,
        0xab, 0xf7, 0x15, 0x88, 0x09, 0xcf, 0x4f, 0x3c,
    };
    const uint8_t iv[16] = {
        0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07,
        0x08, 0x09, 0x0a, 0x0b, 0x0c, 0x0d, 0x0e, 0x0f,
    };

    /* sensitive value */
    uint8_t sensitive[16] = {
        42, 42, 42, 42, 42, 42, 42, 42,
        42, 42, 42, 42, 42, 42, 42, 42,
    };

    aes_ctx_t *ctx = aes_init(key, sizeof(key));
    if (ctx == NULL) {
        fprintf(stderr, "Failed to initialize AES context\n");
        return 1;
    }

    uint8_t ciphertext[16];

    print_hex("plaintext", sensitive, sizeof(sensitive));

    if (aes_encrypt_cbc(ctx, iv, sensitive, sizeof(sensitive), ciphertext) != 0) {
        fprintf(stderr, "Encryption failed\n");
        aes_free(ctx);
        return 1;
    }
    print_hex("ciphertext", ciphertext, sizeof(ciphertext));

    send_via_network(ciphertext, sizeof(ciphertext));

    aes_free(ctx);
    return 0;
}
