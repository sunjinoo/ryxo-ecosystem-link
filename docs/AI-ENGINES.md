# AI engines

Every value below was read from the Hugging Face Hub's own file metadata for the repository named, on
2026-12-08, through https://huggingface.co/api/models/<repo>/tree/main?recursive=true. The size is the
`size` field and the hash is the `lfs.oid`, which is the SHA-256 of the file as the Hub stores it. Nothing
here was measured locally and nothing here was chosen by guesswork.

All three repositories are Apache-2.0, so redistribution by download is permitted.

## Small engine, 522 MB (522,186,592 bytes)
Repository: Qwen/Qwen2.5-0.5B-Instruct-GGUF
File: qwen2.5-0.5b-instruct-q5_k_m.gguf
Size: 522,186,592 bytes
SHA-256: 041474553fcabfc2a2d67903f9d2c2e50bd92528e670da4f33b5d0ce6e59fd55

## Middle engine, 1 to 2 GB
Repository: Qwen/Qwen2.5-1.5B-Instruct-GGUF
File: qwen2.5-1.5b-instruct-q6_k.gguf
Size: 1,464,178,720 bytes
SHA-256: e16d94f3b1eb243f6f6be9eee51090ef5dfd741324394fd5b6e0e425c33df5c7

## Large engine, 7 GB or more
Repository: Qwen/Qwen2.5-7B-Instruct-GGUF
The Hub publishes this one as three shards. They are downloaded and verified as a set, not individually:

qwen2.5-7b-instruct-q8_0-00001-of-00003.gguf  3,980,069,248 bytes
  26e30cb4559f0d9e9e11f34d351292af6f42199ce3fa742b5e7c5af4bc35b0f0
qwen2.5-7b-instruct-q8_0-00002-of-00003.gguf  3,942,935,680 bytes
  e93856ce0cb05d5abd698eb439c0fea3acd412d9040f5ab7d2d4d088add5287d
qwen2.5-7b-instruct-q8_0-00003-of-00003.gguf    175,520,480 bytes
  8f29c0e4173d4d92d35c52a7c5807c34a3edfe6bb078ea785d145b7d88c16e44

Total: 8,098,525,408 bytes.

## Not yet chosen
The separate voice-assistant program's own model. It must satisfy the same rules (real file, published
SHA-256, licence that permits download), and until one is chosen its row says so rather than carrying a
number.
