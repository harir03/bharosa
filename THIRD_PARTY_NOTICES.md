# Third-party notices

Bharosa includes the following open-source projects as git submodules under `third_party/`, each pinned to one commit. Each project's full licence text is in its own repository at that commit (the file named below). If code from one of them is copied into the Bharosa app, its licence file and copyright lines go with it, and Apache-2.0 projects' NOTICE files are reproduced in the app's about screen.

| Path | Project | Licence | Licence file | Copyright (as stated upstream) | Commit |
|---|---|---|---|---|---|
| third_party/hear/sherpa-onnx | https://github.com/k2-fsa/sherpa-onnx | Apache-2.0 | LICENSE | k2-fsa sherpa-onnx authors (no holder line in LICENSE) | 543a4ad07775f3bfc20ff17610848a23c19eba9f |
| third_party/hear/android-vad | https://github.com/gkonovalov/android-vad | MIT | LICENSE.md | Copyright 2023 Georgiy Konovalov | 1b006d0aaf8fa269986a8c95a196055550c9b877 |
| third_party/understand/llama.cpp | https://github.com/ggml-org/llama.cpp | MIT | LICENSE, licenses/ | Copyright (c) 2023-2026 The ggml authors | 451ada150871b11dc8efd4c0111421797f6323ea |
| third_party/understand/llama-bro | https://github.com/whyisitworking/llama-bro | Apache-2.0 | LICENSE, NOTICE | Copyright the Llama Bro authors; bundles llama.cpp (MIT) and others listed in its NOTICE | 507049678417aad992818dd92072578b56d979d0 |
| third_party/understand/SmolChat-Android | https://github.com/shubham0204/SmolChat-Android | Apache-2.0 | LICENSE | Copyright 2024 Shubham Panchal | 76b947b302a1a6334a69002cc46a5efb6a2949d1 |
| third_party/understand/LiteRT-LM | https://github.com/google-ai-edge/LiteRT-LM | Apache-2.0 | LICENSE | Google LLC (no holder line in LICENSE) | e03e442471f13e8f2ccedd0e170bc7eb92ac5576 |
| third_party/understand/gallery | https://github.com/google-ai-edge/gallery | Apache-2.0 | LICENSE | Google LLC (no holder line in LICENSE) | a6fe7794f57ea673c9a3159e126a086ebfb2d590 |
| third_party/understand/Sentence-Embeddings-Android | https://github.com/shubham0204/Sentence-Embeddings-Android | Apache-2.0 | LICENSE | Copyright 2024 Shubham Panchal | 3945171c033e9369f340bed1b82aa118ac4f0dda |
| third_party/do/Shizuku-API | https://github.com/RikkaApps/Shizuku-API | MIT | LICENSE | Copyright (c) 2021 RikkaW | 5ab1d6f844ca6d24fff691bdaa3bc44c308ce1ca |
| third_party/do/Shizuku | https://github.com/RikkaApps/Shizuku | Apache-2.0 | LICENSE | RikkaApps (no holder line in LICENSE) | b844bc491f1790c72328e1a8e5b2349f8978f0ea |
| third_party/do/droidpilot | https://github.com/youichi-uda/droidpilot | MIT | LICENSE | Copyright (c) 2026 youichi-uda | 73e5b3f69bd4ed2077b358c5121941430c199925 |
| third_party/do/Mika | https://github.com/wangzan101/Mika | Apache-2.0 | LICENSE, NOTICE, licenses/ | Copyright 2026 wangzan101 | 6e815e1ba85af231749fb11a960f75ccead1e9a7 |
| third_party/research/kev | https://github.com/jaredpalmer/kev | Apache-2.0 | LICENSE | Copyright 2026 Jared Palmer | 3293aa87b21a121ea36939f684e740e9d1de9cc6 |

Model weights have their own licences and are not in this repository; see docs/OSS_PICKS.md. FunctionGemma is under the Gemma Terms of Use, not an open-source licence.
