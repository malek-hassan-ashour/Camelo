# Third-party notices

License notices for third-party components bundled with the DuckDuckGo Android
app.

## translate-kit 0.4.0

On-device translation and language detection used by page translation
(`:page-translation-impl`). Source: https://github.com/duckduckgo/translate-kit/tree/v0.4.0

### NOTICE

```
translate-kit
Copyright 2026 Marcos Holgado

Licensed under the Apache License, Version 2.0 (the "License"); you may not use
this file except in compliance with the License. You may obtain a copy of the
License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software distributed
under the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR
CONDITIONS OF ANY KIND, either express or implied. See the License for the
specific language governing permissions and limitations under the License.

------------------------------------------------------------------------------

This product bundles and/or links third-party components. Their licenses and
attributions are listed in THIRD_PARTY_LICENSES.md. In particular it wraps the
Bergamot translation engine (mozilla/translations, MPL-2.0) and the CLD2
Compact Language Detector (CLD2Owners/cld2, Apache-2.0), and bundles the
Zstandard decompressor (facebook/zstd, BSD-3-Clause). These are not products
of, and are not endorsed by, Mozilla, Google or Meta. "Mozilla", "Firefox", and
"Bergamot" are trademarks of their respective owners and are used here only to
describe provenance.
```


`translate-kit` is licensed under Apache-2.0 (see [`LICENSE`](https://github.com/duckduckgo/translate-kit/blob/v0.4.0/LICENSE) and [`NOTICE`](https://github.com/duckduckgo/translate-kit/blob/v0.4.0/NOTICE)).
It statically links a number of third-party components into its native library
(`libtranslate-kit.so`). This file lists every such component, its license, and its
copyright holders.

The component list was derived from the symbols actually linked into the built
library, not merely from what the source tree checks out — components that are
vendored but **not** compiled into the shipped artifact (e.g. `fbgemm`, the
`simple-websocket-server`, the WASM/CUDA/ONNX paths) are intentionally omitted.

Each license was read from the component's own license file at the path given in
the table. The full, verbatim texts live in those paths inside the submodules; the
common permissive license bodies are reproduced once below, and the longer
Apache-2.0 and MPL-2.0 texts are referenced where they already exist in-tree.

### Components linked into the published library

| Component | Role | License | Copyright holder(s) | License file |
|-----------|------|---------|---------------------|--------------|
| Bergamot translation engine (`mozilla/translations`, inference layer) | NMT engine wrapper / orchestration | MPL-2.0 | Mozilla Corporation and contributors | [`third_party/translations/LICENSE`](https://github.com/mozilla/translations/blob/dd8b15a05c584df1e527c291d3b3bb91a70b4324/LICENSE) |
| Marian NMT (`marian-fork`) | Neural MT inference core | MIT | Marcin Junczys-Dowmunt, the University of Edinburgh, Adam Mickiewicz University, and contributors | `third_party/translations/inference/marian-fork/LICENSE.md` |
| SentencePiece | Subword tokenization | Apache-2.0 | Google LLC; marian fork © University of Edinburgh and contributors | `.../marian-fork/src/3rd_party/sentencepiece/LICENSE` |
| ssplit-cpp | Sentence splitting | Apache-2.0 | University of Edinburgh | `third_party/translations/inference/3rd_party/ssplit-cpp/LICENSE.md` |
| PCRE2 10.39 | Regex (ssplit-cpp dependency, built internally) | BSD-3-Clause (the "PCRE2 Licence") | University of Cambridge / Philip Hazel; JIT © Zoltan Herczeg and Tilera Corporation | upstream (fetched at build time; see note below) |
| intgemm | int8 GEMM kernels (x86_64) | MIT | University of Edinburgh and contributors | `.../marian-fork/src/3rd_party/intgemm/LICENSE` |
| ruy | float / int8 GEMM kernels (arm64; x86 float sgemm) | Apache-2.0 | Google LLC | `.../marian-fork/src/3rd_party/ruy/LICENSE` |
| simd_utils | SIMD helper routines | BSD-2-Clause | JishinMaster (Antoine Foucault) | `.../marian-fork/src/3rd_party/simd_utils/LICENSE` |
| FAISS (subset) | Similarity-search primitives | MIT | Facebook, Inc. and its affiliates | `.../marian-fork/src/3rd_party/faiss/LICENSE` |
| yaml-cpp | YAML config parsing | MIT | Jesse Beder | `.../marian-fork/src/3rd_party/yaml-cpp/LICENSE` |
| pathie-cpp | Filesystem path handling | BSD-2-Clause | Marvin Gülker | `.../marian-fork/src/3rd_party/pathie-cpp/LICENSE` |
| CLI11 | Command-line / option parsing | BSD-3-Clause | University of Cincinnati, Henry Schreiner | `.../marian-fork/src/3rd_party/CLI/LICENSE` |
| spdlog | Logging | MIT | Gabi Melman | `.../marian-fork/src/3rd_party/spdlog/LICENSE` |
| zlib | Compression | Zlib | Jean-loup Gailly and Mark Adler | `.../marian-fork/src/3rd_party/zlib/README` |
| zstr | zlib C++ stream wrapper | MIT | Matei David, Ontario Institute for Cancer Research | `.../marian-fork/src/3rd_party/zstr/LICENSE` |
| half_float | Half-precision (fp16) type | BSD-3-Clause | Christian Maiwald, Alexander Gessler | `.../marian-fork/src/3rd_party/half_float/umHalf.h` |
| cnpy | NumPy `.npz` I/O | MIT | Carl Rogers | `.../marian-fork/src/3rd_party/cnpy/LICENSE` |
| mio | Memory-mapped file I/O | MIT | https://github.com/mandreyel/mio contributors | `.../marian-fork/src/3rd_party/mio/LICENSE` |
| phf | Perfect-hash function | MIT | William Ahern | `.../marian-fork/src/3rd_party/phf/LICENSE` |
| CLD2 (Compact Language Detector 2) | Offline language detection | Apache-2.0 | Google Inc. | [`third_party/cld2/LICENSE`](https://github.com/CLD2Owners/cld2/blob/b56fa78a2fe44ac2851bae5bf4f4693a0644da7b/LICENSE) |
| Zstandard (zstd) 1.5.7, decompressor only | Model-file decompression | BSD-3-Clause (dual-licensed BSD-3-Clause / GPL-2.0; used under BSD) | Meta Platforms, Inc. and affiliates | [`third_party/zstd/LICENSE`](https://github.com/facebook/zstd/blob/f8745da6ff1ad1e7bab384bd1f9d742439278e99/LICENSE) |

> Paths abbreviated `.../marian-fork/...` are rooted at
> `third_party/translations/inference/marian-fork/...`.

#### PCRE2

PCRE2 is not vendored in the source tree; ssplit-cpp downloads and statically
builds **PCRE2 10.39** when configured with `SSPLIT_USE_INTERNAL_PCRE2=ON` (which
`translate-kit` sets). PCRE2 is distributed under the "PCRE2 Licence", a
BSD-3-Clause-style license: Copyright © University of Cambridge; the original
author is Philip Hazel, and the just-in-time compiler is Copyright © Zoltan
Herczeg and Tilera Corporation. The full text ships with the PCRE2 source as its
`LICENCE` file (https://www.pcre.org/licence.txt).

#### ssplit-cpp `nonbreaking_prefixes` (LGPL-2.1) — not distributed

ssplit-cpp's C++ and CMake code is Apache-2.0. Its `nonbreaking_prefixes/` data
files (copied from the Moses decoder) are LGPL-2.1. As ssplit-cpp's own license
states, **these files are read by the library at runtime and are not compiled
into it.** `translate-kit` runs ssplit in `paragraph` mode and bundles no runtime
prefix data, so no LGPL-2.1 material is distributed in the published artifact.

### Test data — not distributed in the published artifact

The following is used only by the test suite. It is `.gitignore`d (fetched, not
committed) and is **not** packaged into the released AAR (it is bundled into the
instrumented-test APK only, never the `main` source set).

| Artifact | License | Curator / source |
|----------|---------|------------------|
| `bergamot/ende.student.tiny11` (English→German tiny student model) | CC-BY-SA-4.0 | Roman Grundkiewicz, University of Edinburgh — http://statmt.org/bergamot/ |

### License texts

#### Apache-2.0

Applies to `translate-kit` itself, SentencePiece, ssplit-cpp, ruy, and CLD2. The
full Apache License 2.0 text is in [`LICENSE`](https://github.com/duckduckgo/translate-kit/blob/v0.4.0/LICENSE).

#### MPL-2.0

Applies to the Bergamot inference layer. MPL-2.0 is file-level copyleft: the
covered source files remain under MPL-2.0 and may be combined with this project's
Apache-2.0 code. The full text is in
[`third_party/translations/LICENSE`](https://github.com/mozilla/translations/blob/dd8b15a05c584df1e527c291d3b3bb91a70b4324/LICENSE).

#### MIT License

Applies to Marian NMT, yaml-cpp, zstr, cnpy, mio, phf, and spdlog (copyright
holders per the table above):

```
Permission is hereby granted, free of charge, to any person obtaining a copy of
this software and associated documentation files (the "Software"), to deal in the
Software without restriction, including without limitation the rights to use,
copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the
Software, and to permit persons to whom the Software is furnished to do so,
subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN
AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

#### BSD-2-Clause

Applies to simd_utils and pathie-cpp (copyright holders per the table above):

```
Redistribution and use in source and binary forms, with or without modification,
are permitted provided that the following conditions are met:

1. Redistributions of source code must retain the above copyright notice, this
   list of conditions and the following disclaimer.
2. Redistributions in binary form must reproduce the above copyright notice, this
   list of conditions and the following disclaimer in the documentation and/or
   other materials provided with the distribution.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
ANY EXPRESS OR IMPLIED WARRANTIES ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT
HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
EXEMPLARY, OR CONSEQUENTIAL DAMAGES ARISING IN ANY WAY OUT OF THE USE OF THIS
SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
```

#### BSD-3-Clause

Applies to CLI11, half_float, Zstandard, and PCRE2 (the PCRE2 Licence) (copyright holders per
the table above). Same terms as BSD-2-Clause, plus:

```
3. Neither the name of the copyright holder nor the names of its contributors may
   be used to endorse or promote products derived from this software without
   specific prior written permission.
```

#### Zlib License

Applies to zlib (© Jean-loup Gailly and Mark Adler):

```
This software is provided 'as-is', without any express or implied warranty. In no
event will the authors be held liable for any damages arising from the use of this
software.

Permission is granted to anyone to use this software for any purpose, including
commercial applications, and to alter it and redistribute it freely, subject to
the following restrictions:

1. The origin of this software must not be misrepresented; you must not claim that
   you wrote the original software. If you use this software in a product, an
   acknowledgment in the product documentation would be appreciated but is not
   required.
2. Altered source versions must be plainly marked as such, and must not be
   misrepresented as being the original software.
3. This notice may not be removed or altered from any source distribution.
```

#### CC-BY-SA-4.0

Applies to the test model only (not distributed; see above). Full text:
https://creativecommons.org/licenses/by-sa/4.0/legalcode

### Trademarks

The names "Mozilla", "Firefox", "Bergamot", and "Google" are trademarks of their
respective owners and are used here only to describe the provenance of the
components above. `translate-kit` is not a product of, and is not endorsed by,
Mozilla or Google. See [`NOTICE`](https://github.com/duckduckgo/translate-kit/blob/v0.4.0/NOTICE).

---

## Brave adblock-rust 0.13.7 (CAMELO Additional Content-Blocking Layer)

CAMELO integrates the official **Brave `adblock-rust`** engine through a minimal
project-owned Rust JNI bridge (`native/camelo_adblock_jni/`, compiled to
`libcamelo_adblock.so`).

- **Repository:** https://github.com/brave/adblock-rust
- **Pinned Tag:** `v0.13.7`
- **Pinned Commit:** `fe960fbf5485b9f266e5a7f64973aadbd430c60c`
- **Crate:** `adblock = "=0.13.7"` (features: `embedded-domain-resolver`, `full-regex-handling`; `single-thread` disabled for `Send + Sync`)
- **License:** Mozilla Public License Version 2.0 (MPL-2.0) — https://github.com/brave/adblock-rust/blob/v0.13.7/LICENSE
- **Source & Modifications:** `adblock-rust` source is unmodified and consumed directly from crates.io via `native/camelo_adblock_jni/Cargo.toml`. The project-owned JNI wrapper (`native/camelo_adblock_jni/src/lib.rs`) is also licensed under MPL-2.0.
- **Bridge Dependency:** `jni = "=0.21.1"` (dual-licensed MIT OR Apache-2.0 — https://github.com/jni-rs/jni-rs)

### Runtime Filter Lists (Downloaded Over HTTPS — Not Statically Bundled)

CAMELO does not redistribute or modify EasyList or EasyPrivacy files inside the APK.
When the Brave layer is enabled, the browser downloads them directly over HTTPS from
their official source and validates them before local activation:

| List | Official URL | Format | License | Attribution |
|------|--------------|--------|---------|-------------|
| **EasyList** | `https://easylist.to/easylist/easylist.txt` | Adblock Plus 2.0 | GPLv3+ / CC BY-SA 3.0+ | The EasyList authors (https://easylist.to/) |
| **EasyPrivacy** | `https://easylist.to/easylist/easyprivacy.txt` | Adblock Plus 1.1 | GPLv3+ / CC BY-SA 3.0+ | The EasyList authors (https://easylist.to/) |

Licence page: https://easylist.to/pages/licence.html

"Brave" is a trademark of Brave Software, Inc. Used here strictly to identify the
upstream open-source `adblock-rust` library; CAMELO is not affiliated with or endorsed
by Brave Software, Inc.

---

## Anti-Fingerprinting Protection (CAMELO Additional Layer)

CAMELO reuses and adapts two proven open-source projects inside separate,
license-segregated WebView document-start JavaScript assets under
`app/src/main/assets/antifingerprint/`.

### 1. DuckDuckGo `content-scope-scripts` (`released/26.3.0`)

- **Repository:** https://github.com/duckduckgo/content-scope-scripts
- **Pinned Branch / Commit:** `released/26.3.0` (`8990755a4a05b653add7325a82462ced660b0412`)
- **License:** Apache License, Version 2.0 (Apache-2.0) — https://github.com/duckduckgo/content-scope-scripts/blob/8990755a4a05b653add7325a82462ced660b0412/LICENSE.md
- **Bundled Asset:** `app/src/main/assets/antifingerprint/ddg_core_protections.js`
- **Adapted Modules:** `fingerprinting-canvas.js`, `canvas.js`, `fingerprinting-audio.js`, `fingerprinting-hardware.js`, `fingerprinting-screen-size.js`, `fingerprinting-battery.js`, `fingerprinting-temporary-storage.js`, and `iterateDataKey`/`nextRandom` from `utils.js`.
- **Modifications:** Consolidated into a self-contained document-start script without bundler dependencies; replaced `sjcl` HMAC-SHA256 with a minimal FIPS 180-4 SHA-256 + RFC 2104 HMAC helper and `seedrandom` with deterministic Mulberry32; added JSON config gating (`mode`, `sessionKey`, `allowlist`), STRICT-only WebGL `readPixels` perturbation reusing `modifyPixelData`, and `Function.prototype.toString` preservation.
- **Copyright:** Copyright (c) 2010–2026 Duck Duck Go, Inc. (modifications Copyright (c) 2026 CAMELO Browser).

### 2. `kkapsner/CanvasBlocker` (DOMRect & TextMetrics — Strict Mode Only)

- **Repository:** https://github.com/kkapsner/CanvasBlocker
- **Pinned Commit:** `c813333ba94a435d3c164b17320821531834285a`
- **License:** Mozilla Public License Version 2.0 (MPL-2.0) — https://github.com/kkapsner/CanvasBlocker/blob/c813333ba94a435d3c164b17320821531834285a/LICENSE.txt
- **Bundled Asset:** `app/src/main/assets/antifingerprint/canvasblocker_strict_rects.js` (kept strictly separate from Apache-2.0 files to preserve MPL-2.0 file-level copyleft).
- **Adapted Modules:** `lib/modifiedDOMRectAPI.js` and `lib/modifiedTextMetricsAPI.js`.
- **Scope:** Executed only when CAMELO Fingerprinting Protection is set to `STRICT` mode on non-allowlisted websites.

---

## Reader Mode & RSS News Feed Libraries

- **`dankito/Readability4J` `1.0.8`** — https://github.com/dankito/Readability4J (`net.dankito.readability4j:readability4j:1.0.8`) — **Apache-2.0**. Extracts primary article content for CAMELO Reader Mode. Transitive `jsoup 1.11.2` excluded in favor of `jsoup 1.21.1`.
- **`jhy/jsoup` `1.21.1`** — https://github.com/jhy/jsoup (`org.jsoup:jsoup:1.21.1`) — **MIT**. Sanitizes extracted Reader Mode HTML (preventing scripts, inline event handlers, and unsafe URL schemes) and cleans RSS feed HTML descriptions.
- **`prof18/RSS-Parser` `6.0.10`** — https://github.com/prof18/RSS-Parser (`com.prof18.rssparser:rssparser:6.0.10`) — **Apache-2.0**. Parses live RSS/Atom feeds in CAMELO Discover Stories.



