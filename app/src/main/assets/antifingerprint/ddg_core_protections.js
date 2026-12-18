/*
 * Copyright (c) 2010-2026 Duck Duck Go, Inc. (original content-scope-scripts)
 * Modifications Copyright (c) 2026 CAMELO Browser
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Upstream source: https://github.com/duckduckgo/content-scope-scripts
 * Pinned commit: 8990755a4a05b653add7325a82462ced660b0412 (released/26.3.0)
 * Adapted modules:
 *   - injected/src/features/fingerprinting-canvas.js
 *   - injected/src/canvas.js
 *   - injected/src/features/fingerprinting-audio.js
 *   - injected/src/features/fingerprinting-hardware.js
 *   - injected/src/features/fingerprinting-screen-size.js
 *   - injected/src/features/fingerprinting-battery.js
 *   - injected/src/features/fingerprinting-temporary-storage.js
 *   - injected/src/utils.js (iterateDataKey, nextRandom)
 *
 * Modifications for CAMELO Android WebView:
 *   - Consolidated into a self-contained document-start script without bundler dependencies.
 *   - Replaced sjcl HMAC-SHA256 dependency with minimal standard FIPS 180-4 SHA-256 + RFC 2104 HMAC
 *     and replaced seedrandom with deterministic Mulberry32 seeded from the HMAC output.
 *   - Added JSON config gating (mode: STANDARD | STRICT | DISABLED, sessionKey, allowlist).
 *   - Added STRICT-only WebGL readPixels pixel perturbation reusing modifyPixelData (no duplicate hooks).
 *   - Added clean native toString preservation via WeakMap.
 */
(function () {
    'use strict';

    if (globalThis.__cameloFpCoreInstalled) {
        return;
    }

    const config = globalThis.__cameloFpConfig;
    if (!config || config.mode === 'DISABLED') {
        return;
    }

    const rawHost = (globalThis.location && typeof globalThis.location.hostname === 'string')
        ? globalThis.location.hostname.toLowerCase().replace(/\.$/, '').replace(/^www\./, '')
        : '';

    function isHostAllowlisted(host, allowlist) {
        if (!host || !Array.isArray(allowlist) || allowlist.length === 0) {
            return false;
        }
        for (let i = 0; i < allowlist.length; i++) {
            const raw = allowlist[i];
            if (typeof raw !== 'string') continue;
            const entry = raw.toLowerCase().trim().replace(/\.$/, '').replace(/^www\./, '');
            if (!entry) continue;
            if (host === entry || host.endsWith('.' + entry)) {
                return true;
            }
        }
        return false;
    }

    if (isHostAllowlisted(rawHost, config.allowlist)) {
        return;
    }

    globalThis.__cameloFpCoreInstalled = true;

    const isStrict = config.mode === 'STRICT';
    const sessionKey = typeof config.sessionKey === 'string' && config.sessionKey.length > 0
        ? config.sessionKey
        : 'camelo-session';
    const domainKey = rawHost || 'local-document';

    // Preserve natural Function.prototype.toString output for wrapped methods/getters.
    const nativeToString = Function.prototype.toString;
    const toStringMap = new WeakMap();
    try {
        const wrappedToString = function toString() {
            if (toStringMap.has(this)) {
                return toStringMap.get(this);
            }
            return Reflect.apply(nativeToString, this, arguments);
        };
        toStringMap.set(wrappedToString, nativeToString.call(nativeToString));
        Object.defineProperty(Function.prototype, 'toString', {
            value: wrappedToString,
            writable: true,
            configurable: true,
        });
    } catch (_) {}

    function wrapMethod(proto, methodName, wrapperFactory) {
        if (!proto) return null;
        const descriptor = Object.getOwnPropertyDescriptor(proto, methodName);
        if (!descriptor || typeof descriptor.value !== 'function') return null;
        const nativeFn = descriptor.value;
        const wrappedFn = wrapperFactory(nativeFn);
        try {
            toStringMap.set(wrappedFn, nativeToString.call(nativeFn));
        } catch (_) {}
        try {
            Object.defineProperty(proto, methodName, {
                value: wrappedFn,
                writable: descriptor.writable,
                enumerable: descriptor.enumerable,
                configurable: descriptor.configurable,
            });
            return nativeFn;
        } catch (_) {
            return null;
        }
    }

    function wrapGetter(proto, propName, getterFn) {
        if (!proto) return;
        const descriptor = Object.getOwnPropertyDescriptor(proto, propName);
        if (descriptor && descriptor.configurable === false) return;
        try {
            if (descriptor && typeof descriptor.get === 'function') {
                toStringMap.set(getterFn, nativeToString.call(descriptor.get));
            } else {
                toStringMap.set(getterFn, 'function get ' + propName + '() { [native code] }');
            }
        } catch (_) {}
        try {
            Object.defineProperty(proto, propName, {
                get: getterFn,
                set: descriptor && descriptor.set ? descriptor.set : undefined,
                enumerable: descriptor ? descriptor.enumerable : true,
                configurable: true,
            });
        } catch (_) {}
    }

    // Standard FIPS 180-4 SHA-256 + RFC 2104 HMAC-SHA256 (UTF-8 byte encoder).
    const SHA256_K = new Uint32Array([
        0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
        0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
        0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
        0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
        0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
        0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
        0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
        0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
    ]);

    function utf8Bytes(str) {
        const s = String(str);
        const bytes = [];
        for (let i = 0; i < s.length; i++) {
            let code = s.charCodeAt(i);
            if (code < 0x80) {
                bytes.push(code);
            } else if (code < 0x800) {
                bytes.push(0xc0 | (code >> 6), 0x80 | (code & 0x3f));
            } else if (code >= 0xd800 && code <= 0xdbff && i + 1 < s.length) {
                const next = s.charCodeAt(++i);
                const cp = 0x10000 + (((code & 0x3ff) << 10) | (next & 0x3ff));
                bytes.push(
                    0xf0 | (cp >> 18),
                    0x80 | ((cp >> 12) & 0x3f),
                    0x80 | ((cp >> 6) & 0x3f),
                    0x80 | (cp & 0x3f)
                );
            } else {
                bytes.push(0xe0 | (code >> 12), 0x80 | ((code >> 6) & 0x3f), 0x80 | (code & 0x3f));
            }
        }
        return new Uint8Array(bytes);
    }

    function rotr(x, n) {
        return (x >>> n) | (x << (32 - n));
    }

    function sha256Bytes(msgBytes) {
        const bitLen = msgBytes.length * 8;
        const paddedLen = Math.ceil((msgBytes.length + 9) / 64) * 64;
        const padded = new Uint8Array(paddedLen);
        padded.set(msgBytes);
        padded[msgBytes.length] = 0x80;
        const view = new DataView(padded.buffer);
        view.setUint32(paddedLen - 8, Math.floor(bitLen / 0x100000000), false);
        view.setUint32(paddedLen - 4, bitLen >>> 0, false);

        let h0 = 0x6a09e667, h1 = 0xbb67ae85, h2 = 0x3c6ef372, h3 = 0xa54ff53a;
        let h4 = 0x510e527f, h5 = 0x9b05688c, h6 = 0x1f83d9ab, h7 = 0x5be0cd19;
        const w = new Uint32Array(64);

        for (let offset = 0; offset < paddedLen; offset += 64) {
            for (let i = 0; i < 16; i++) {
                w[i] = view.getUint32(offset + i * 4, false);
            }
            for (let i = 16; i < 64; i++) {
                const s0 = rotr(w[i - 15], 7) ^ rotr(w[i - 15], 18) ^ (w[i - 15] >>> 3);
                const s1 = rotr(w[i - 2], 17) ^ rotr(w[i - 2], 19) ^ (w[i - 2] >>> 10);
                w[i] = (w[i - 16] + s0 + w[i - 7] + s1) >>> 0;
            }
            let a = h0, b = h1, c = h2, d = h3, e = h4, f = h5, g = h6, h = h7;
            for (let i = 0; i < 64; i++) {
                const S1 = rotr(e, 6) ^ rotr(e, 11) ^ rotr(e, 25);
                const ch = (e & f) ^ (~e & g);
                const temp1 = (h + S1 + ch + SHA256_K[i] + w[i]) >>> 0;
                const S0 = rotr(a, 2) ^ rotr(a, 13) ^ rotr(a, 22);
                const maj = (a & b) ^ (a & c) ^ (b & c);
                const temp2 = (S0 + maj) >>> 0;
                h = g; g = f; f = e; e = (d + temp1) >>> 0;
                d = c; c = b; b = a; a = (temp1 + temp2) >>> 0;
            }
            h0 = (h0 + a) >>> 0; h1 = (h1 + b) >>> 0; h2 = (h2 + c) >>> 0; h3 = (h3 + d) >>> 0;
            h4 = (h4 + e) >>> 0; h5 = (h5 + f) >>> 0; h6 = (h6 + g) >>> 0; h7 = (h7 + h) >>> 0;
        }

        const out = new Uint8Array(32);
        const outView = new DataView(out.buffer);
        outView.setUint32(0, h0, false); outView.setUint32(4, h1, false);
        outView.setUint32(8, h2, false); outView.setUint32(12, h3, false);
        outView.setUint32(16, h4, false); outView.setUint32(20, h5, false);
        outView.setUint32(24, h6, false); outView.setUint32(28, h7, false);
        return out;
    }

    function hmacSha256Hex(keyStr, dataStr) {
        let keyBytes = utf8Bytes(keyStr);
        if (keyBytes.length > 64) {
            keyBytes = sha256Bytes(keyBytes);
        }
        const block = new Uint8Array(64);
        block.set(keyBytes);
        const ipad = new Uint8Array(64);
        const opad = new Uint8Array(64);
        for (let i = 0; i < 64; i++) {
            ipad[i] = block[i] ^ 0x36;
            opad[i] = block[i] ^ 0x5c;
        }
        const msg = utf8Bytes(dataStr);
        const inner = new Uint8Array(64 + msg.length);
        inner.set(ipad);
        inner.set(msg, 64);
        const innerHash = sha256Bytes(inner);
        const outer = new Uint8Array(64 + 32);
        outer.set(opad);
        outer.set(innerHash, 64);
        const digest = sha256Bytes(outer);
        let hex = '';
        for (let i = 0; i < digest.length; i++) {
            hex += digest[i].toString(16).padStart(2, '0');
        }
        return hex;
    }

    function getDataKeySync(sKey, dKey, inputData) {
        return hmacSha256Hex(sKey + dKey, String(inputData));
    }

    function createSeededRng(hexHash) {
        let seed = parseInt(hexHash.slice(0, 8), 16) >>> 0;
        return function () {
            seed = (seed + 0x6d2b79f5) >>> 0;
            let t = seed;
            t = Math.imul(t ^ (t >>> 15), t | 1);
            t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
            return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
        };
    }

    function nextRandom(v) {
        return Math.abs((v >> 1) | (((v << 62) ^ (v << 61)) & (~(~0 << 63) << 62)));
    }

    function iterateDataKey(key, callback) {
        let item = key.charCodeAt(0);
        for (let i = 0; i < key.length; i++) {
            let byte = key.charCodeAt(i);
            for (let j = 8; j >= 0; j--) {
                const res = callback(item, byte);
                if (res === null) return;
                item = nextRandom(item);
                byte = byte >> 1;
            }
        }
    }

    // Expose deterministic keyed helper for the separate MPL-2.0 Strict DOMRect/TextMetrics module.
    globalThis.__cameloFpKeyedHex = function (salt, inputData) {
        return getDataKeySync(sessionKey + ':' + salt, domainKey, inputData);
    };

    // -------------------------------------------------------------------------
    // 1. Canvas 2D & WebGL Rasterization (from duckduckgo/content-scope-scripts)
    // -------------------------------------------------------------------------
    function shouldIgnorePixel(data, index) {
        return data[index + 3] === 0;
    }

    function pixelsSame(data, index, index2) {
        return (
            data[index] === data[index2] &&
            data[index + 1] === data[index2 + 1] &&
            data[index + 2] === data[index2 + 2] &&
            data[index + 3] === data[index2 + 3]
        );
    }

    function adjacentSame(data, index, width) {
        const widthPixel = width * 4;
        const x = index % widthPixel;
        const maxLength = data.length;
        if (x < widthPixel) {
            const right = index + 4;
            if (right + 3 < maxLength && !pixelsSame(data, index, right)) return false;
            const diagRU = right - widthPixel;
            if (diagRU > 0 && diagRU + 3 < maxLength && !pixelsSame(data, index, diagRU)) return false;
            const diagRD = right + widthPixel;
            if (diagRD < maxLength && diagRD + 3 < maxLength && !pixelsSame(data, index, diagRD)) return false;
        }
        if (x > 0) {
            const left = index - 4;
            if (left >= 0 && !pixelsSame(data, index, left)) return false;
            const diagLU = left - widthPixel;
            if (diagLU > 0 && !pixelsSame(data, index, diagLU)) return false;
            const diagLD = left + widthPixel;
            if (diagLD < maxLength && diagLD + 3 < maxLength && !pixelsSame(data, index, diagLD)) return false;
        }
        const up = index - widthPixel;
        if (up > 0 && !pixelsSame(data, index, up)) return false;
        const down = index + widthPixel;
        if (down < maxLength && down + 3 < maxLength && !pixelsSame(data, index, down)) return false;
        return true;
    }

    function modifyPixelData(imageData, dKey, sKey, width) {
        if (!imageData || !imageData.data || !width) return imageData;
        const d = imageData.data;
        const pixelCount = d.length;
        let checkSum = 0;
        const mappingArray = [];
        for (let i = 0; i < pixelCount; i += 4) {
            if (!shouldIgnorePixel(d, i) && !adjacentSame(d, i, width)) {
                mappingArray.push(i);
                checkSum += d[i] + d[i + 1] + d[i + 2] + d[i + 3];
            }
        }
        if (mappingArray.length === 0) return imageData;
        const windowHash = getDataKeySync(sKey, dKey, checkSum);
        const rng = createSeededRng(windowHash);
        for (let i = 0; i < mappingArray.length; i++) {
            const byte = Math.floor(rng() * 10);
            const channel = byte % 3;
            const pixelCanvasIndex = mappingArray[i] + channel;
            d[pixelCanvasIndex] = d[pixelCanvasIndex] ^ (byte & 0x1);
        }
        return imageData;
    }

    try {
        const unsafeCanvases = new WeakSet();
        const canvasContexts = new WeakMap();
        const canvasCache = new WeakMap();

        function clearCache(canvas) {
            if (canvas) canvasCache.delete(canvas);
        }

        function treatAsUnsafe(canvas) {
            if (!canvas) return;
            unsafeCanvases.add(canvas);
            clearCache(canvas);
        }

        if (globalThis.HTMLCanvasElement && globalThis.CanvasRenderingContext2D) {
            const canvasProto = globalThis.HTMLCanvasElement.prototype;
            const ctx2dProto = globalThis.CanvasRenderingContext2D.prototype;

            wrapMethod(canvasProto, 'getContext', function (nativeGetContext) {
                return function getContext() {
                    const context = Reflect.apply(nativeGetContext, this, arguments);
                    try {
                        if (context) canvasContexts.set(this, context);
                    } catch (_) {}
                    return context;
                };
            });

            const safeMethods = ['putImageData', 'drawImage'];
            for (const methodName of safeMethods) {
                wrapMethod(ctx2dProto, methodName, function (nativeFn) {
                    return function () {
                        if (
                            methodName === 'drawImage' &&
                            arguments[0] &&
                            globalThis.HTMLCanvasElement &&
                            arguments[0] instanceof globalThis.HTMLCanvasElement
                        ) {
                            treatAsUnsafe(arguments[0]);
                        } else if (this && this.canvas) {
                            clearCache(this.canvas);
                        }
                        return Reflect.apply(nativeFn, this, arguments);
                    };
                });
            }

            const unsafeMethods = [
                'strokeRect', 'bezierCurveTo', 'quadraticCurveTo', 'arcTo', 'ellipse',
                'rect', 'fill', 'stroke', 'lineTo', 'beginPath', 'closePath', 'arc',
                'fillText', 'fillRect', 'strokeText', 'createConicGradient',
                'createLinearGradient', 'createRadialGradient', 'createPattern',
            ];
            for (const methodName of unsafeMethods) {
                if (methodName in ctx2dProto) {
                    wrapMethod(ctx2dProto, methodName, function (nativeFn) {
                        return function () {
                            if (this && this.canvas) treatAsUnsafe(this.canvas);
                            return Reflect.apply(nativeFn, this, arguments);
                        };
                    });
                }
            }

            // WebGL / WebGL2 context tracking (plus STRICT-mode readPixels perturbation)
            const glContexts = [];
            if (globalThis.WebGLRenderingContext) glContexts.push(globalThis.WebGLRenderingContext);
            if (globalThis.WebGL2RenderingContext) glContexts.push(globalThis.WebGL2RenderingContext);
            const unsafeGlMethods = [
                'commit', 'compileShader', 'shaderSource', 'attachShader',
                'createProgram', 'linkProgram', 'drawElements', 'drawArrays',
            ];
            for (const GlCtx of glContexts) {
                for (const methodName of unsafeGlMethods) {
                    if (methodName in GlCtx.prototype) {
                        wrapMethod(GlCtx.prototype, methodName, function (nativeFn) {
                            return function () {
                                if (this && this.canvas) treatAsUnsafe(this.canvas);
                                return Reflect.apply(nativeFn, this, arguments);
                            };
                        });
                    }
                }
                if (isStrict && 'readPixels' in GlCtx.prototype) {
                    wrapMethod(GlCtx.prototype, 'readPixels', function (nativeReadPixels) {
                        return function readPixels() {
                            const result = Reflect.apply(nativeReadPixels, this, arguments);
                            try {
                                const width = arguments[2];
                                const format = arguments[4];
                                const type = arguments[5];
                                const pixels = arguments[6];
                                const RGBA = this.RGBA !== undefined ? this.RGBA : 0x1908;
                                const UNSIGNED_BYTE = this.UNSIGNED_BYTE !== undefined ? this.UNSIGNED_BYTE : 0x1401;
                                if (
                                    format === RGBA &&
                                    type === UNSIGNED_BYTE &&
                                    pixels instanceof Uint8Array &&
                                    width > 0
                                ) {
                                    modifyPixelData({ data: pixels, width: width }, domainKey, sessionKey, width);
                                }
                            } catch (_) {}
                            return result;
                        };
                    });
                }
            }

            const nativeGetImageData = wrapMethod(ctx2dProto, 'getImageData', function (nativeFn) {
                return function getImageData() {
                    if (!this || !this.canvas || !unsafeCanvases.has(this.canvas)) {
                        return Reflect.apply(nativeFn, this, arguments);
                    }
                    try {
                        const cached = getCachedOffScreenCanvasOrCompute(this.canvas);
                        return Reflect.apply(nativeFn, cached.offScreenCtx, arguments);
                    } catch (_) {
                        return Reflect.apply(nativeFn, this, arguments);
                    }
                };
            });

            function clearCanvas(canvasCtx) {
                canvasCtx.save();
                canvasCtx.globalCompositeOperation = 'destination-out';
                canvasCtx.fillStyle = 'rgb(255,255,255)';
                canvasCtx.fillRect(0, 0, canvasCtx.canvas.width, canvasCtx.canvas.height);
                canvasCtx.restore();
            }

            function computeOffScreenCanvas(canvas) {
                let ctx = canvasContexts.get(canvas);
                if (!ctx) ctx = canvas.getContext('2d');
                const offScreenCanvas = globalThis.document.createElement('canvas');
                offScreenCanvas.width = canvas.width;
                offScreenCanvas.height = canvas.height;
                const offScreenCtx = offScreenCanvas.getContext('2d');
                let rasterizedCtx = ctx;
                const rasterizeToCanvas = !(ctx instanceof globalThis.CanvasRenderingContext2D);
                if (rasterizeToCanvas) {
                    rasterizedCtx = offScreenCtx;
                    offScreenCtx.drawImage(canvas, 0, 0);
                }
                let imageData = nativeGetImageData.apply(rasterizedCtx, [0, 0, canvas.width, canvas.height]);
                imageData = modifyPixelData(imageData, domainKey, sessionKey, canvas.width);
                if (rasterizeToCanvas) {
                    clearCanvas(offScreenCtx);
                }
                offScreenCtx.putImageData(imageData, 0, 0);
                return { offScreenCanvas: offScreenCanvas, offScreenCtx: offScreenCtx };
            }

            function getCachedOffScreenCanvasOrCompute(canvas) {
                if (canvasCache.has(canvas)) {
                    return canvasCache.get(canvas);
                }
                const computed = computeOffScreenCanvas(canvas);
                canvasCache.set(canvas, computed);
                return computed;
            }

            const canvasMethods = ['toDataURL', 'toBlob'];
            for (const methodName of canvasMethods) {
                wrapMethod(canvasProto, methodName, function (nativeFn) {
                    return function () {
                        if (!unsafeCanvases.has(this)) {
                            return Reflect.apply(nativeFn, this, arguments);
                        }
                        try {
                            const cached = getCachedOffScreenCanvasOrCompute(this);
                            return Reflect.apply(nativeFn, cached.offScreenCanvas, arguments);
                        } catch (_) {
                            return Reflect.apply(nativeFn, this, arguments);
                        }
                    };
                });
            }
        }
    } catch (_) {}

    // -------------------------------------------------------------------------
    // 2. AudioContext / OfflineAudioContext (from duckduckgo/content-scope-scripts)
    // -------------------------------------------------------------------------
    try {
        const cacheExpiryMs = 60;
        const audioCache = new WeakMap();

        function safeArgsKey(args) {
            try {
                return JSON.stringify(Array.prototype.slice.call(args));
            } catch (_) {
                return '';
            }
        }

        function transformAudioArray(channelData, thisArg, callArgs) {
            if (!channelData || !channelData.length) return;
            const argsKey = safeArgsKey(callArgs);
            const now = Date.now();
            let entry = audioCache.get(thisArg);
            let audioKey = null;
            if (entry && entry.argsKey === argsKey && entry.expires > now) {
                entry.expires = now + cacheExpiryMs;
                audioKey = entry.audioKey;
            }
            if (!audioKey) {
                let cdSum = 0;
                for (let i = 0; i < channelData.length; i++) {
                    cdSum += channelData[i];
                }
                if (cdSum === 0) return;
                audioKey = getDataKeySync(sessionKey, domainKey, cdSum);
                audioCache.set(thisArg, { argsKey: argsKey, expires: now + cacheExpiryMs, audioKey: audioKey });
            }
            iterateDataKey(audioKey, function (item, byte) {
                const idx = item % channelData.length;
                let factor = byte * 0.0000001;
                if (byte ^ 0x1) factor = -factor;
                channelData[idx] = channelData[idx] + factor;
            });
        }

        if (globalThis.AudioBuffer && globalThis.AudioBuffer.prototype) {
            wrapMethod(globalThis.AudioBuffer.prototype, 'getChannelData', function (nativeFn) {
                return function getChannelData() {
                    const channelData = Reflect.apply(nativeFn, this, arguments);
                    try {
                        transformAudioArray(channelData, this, arguments);
                    } catch (_) {}
                    return channelData;
                };
            });

            wrapMethod(globalThis.AudioBuffer.prototype, 'copyFromChannel', function (nativeFn) {
                return function copyFromChannel() {
                    const source = arguments[0];
                    const channelNumber = arguments[1];
                    const startInChannel = arguments[2] || 0;
                    if (
                        !this ||
                        channelNumber >= this.numberOfChannels ||
                        startInChannel >= this.length ||
                        !source
                    ) {
                        return Reflect.apply(nativeFn, this, arguments);
                    }
                    try {
                        const data = this.getChannelData(channelNumber);
                        const len = Math.min(source.length, data.length - startInChannel);
                        for (let i = 0; i < len; i++) {
                            source[i] = data[startInChannel + i];
                        }
                    } catch (_) {
                        return Reflect.apply(nativeFn, this, arguments);
                    }
                };
            });
        }

        if (globalThis.AnalyserNode && globalThis.AnalyserNode.prototype) {
            const analyserMethods = [
                'getByteTimeDomainData', 'getFloatTimeDomainData',
                'getByteFrequencyData', 'getFloatFrequencyData',
            ];
            for (const methodName of analyserMethods) {
                wrapMethod(globalThis.AnalyserNode.prototype, methodName, function (nativeFn) {
                    return function () {
                        const res = Reflect.apply(nativeFn, this, arguments);
                        try {
                            transformAudioArray(arguments[0], this, arguments);
                        } catch (_) {}
                        return res;
                    };
                });
            }
        }
    } catch (_) {}

    // -------------------------------------------------------------------------
    // 3. Navigator & Hardware Properties (from duckduckgo/content-scope-scripts)
    // -------------------------------------------------------------------------
    try {
        if (globalThis.Navigator && globalThis.Navigator.prototype) {
            wrapGetter(globalThis.Navigator.prototype, 'keyboard', function keyboard() {
                return undefined;
            });
            wrapGetter(globalThis.Navigator.prototype, 'hardwareConcurrency', function hardwareConcurrency() {
                return 2;
            });
            wrapGetter(globalThis.Navigator.prototype, 'deviceMemory', function deviceMemory() {
                return 8;
            });
        }
    } catch (_) {}

    // -------------------------------------------------------------------------
    // 4. Screen & Window Geometry (from duckduckgo/content-scope-scripts)
    // -------------------------------------------------------------------------
    try {
        if (globalThis.Screen && globalThis.Screen.prototype && globalThis.screen) {
            const origAvailTop = globalThis.screen.availTop;
            const origAvailLeft = globalThis.screen.availLeft;
            const origAvailWidth = globalThis.screen.availWidth;
            const origAvailHeight = globalThis.screen.availHeight;
            const forcedAvailWidth = globalThis.screen.width;
            const forcedAvailHeight = globalThis.screen.height;

            wrapGetter(globalThis.Screen.prototype, 'availTop', function () { return 0; });
            wrapGetter(globalThis.Screen.prototype, 'availLeft', function () { return 0; });
            wrapGetter(globalThis.Screen.prototype, 'availWidth', function () { return forcedAvailWidth; });
            wrapGetter(globalThis.Screen.prototype, 'availHeight', function () { return forcedAvailHeight; });
            wrapGetter(globalThis.Screen.prototype, 'colorDepth', function () { return 24; });
            wrapGetter(globalThis.Screen.prototype, 'pixelDepth', function () { return 24; });

            const normalizeDim = function (value, target) {
                if (!target) return value;
                if (value > target) return value % target;
                if (value < 0) return target + value;
                return value;
            };

            const setWindowProp = function (prop, value) {
                try {
                    Object.defineProperty(globalThis, prop, {
                        get: function () { return value; },
                        set: function () {},
                        configurable: true,
                        enumerable: true,
                    });
                } catch (_) {}
            };

            const setWindowDimensions = function () {
                try {
                    const topWin = globalThis.top;
                    const normY = normalizeDim(globalThis.screenY, globalThis.screen.height);
                    const normX = normalizeDim(globalThis.screenX, globalThis.screen.width);
                    const finalY = normY <= origAvailTop ? 0 : normY;
                    const finalX = normX <= origAvailLeft ? 0 : normX;
                    setWindowProp('screenY', finalY);
                    setWindowProp('screenTop', finalY);
                    setWindowProp('screenX', finalX);
                    setWindowProp('screenLeft', finalX);
                    if (topWin && topWin.screen) {
                        if (topWin.outerHeight >= origAvailHeight - 1) {
                            setWindowProp('outerHeight', topWin.screen.height);
                        }
                        if (topWin.outerWidth >= origAvailWidth - 1) {
                            setWindowProp('outerWidth', topWin.screen.width);
                        }
                    }
                } catch (_) {}
            };

            setWindowDimensions();
            if (typeof globalThis.addEventListener === 'function') {
                globalThis.addEventListener('resize', setWindowDimensions);
            }
        }
    } catch (_) {}

    // -------------------------------------------------------------------------
    // 5. Battery Status API (from duckduckgo/content-scope-scripts)
    // -------------------------------------------------------------------------
    try {
        if (globalThis.navigator && globalThis.navigator.getBattery && globalThis.BatteryManager && globalThis.BatteryManager.prototype) {
            const bmProto = globalThis.BatteryManager.prototype;
            const spoofed = { charging: true, chargingTime: 0, dischargingTime: Infinity, level: 1 };
            for (const key of Object.keys(spoofed)) {
                const val = spoofed[key];
                wrapGetter(bmProto, key, function () { return val; });
            }
            const eventProps = ['onchargingchange', 'onchargingtimechange', 'ondischargingtimechange', 'onlevelchange'];
            for (const ep of eventProps) {
                try {
                    Object.defineProperty(bmProto, ep, {
                        enumerable: true,
                        configurable: true,
                        get: function () { return null; },
                        set: function (x) { return x; },
                    });
                } catch (_) {}
            }
        }
    } catch (_) {}

    // -------------------------------------------------------------------------
    // 6. Temporary Storage Quota Cap (from duckduckgo/content-scope-scripts)
    // -------------------------------------------------------------------------
    try {
        if (globalThis.navigator && globalThis.navigator.webkitTemporaryStorage &&
            typeof globalThis.navigator.webkitTemporaryStorage.queryUsageAndQuota === 'function'
        ) {
            const tStorage = globalThis.navigator.webkitTemporaryStorage;
            const origQuery = tStorage.queryUsageAndQuota;
            tStorage.queryUsageAndQuota = function queryUsageAndQuota(callback, errCallback) {
                const wrappedCb = function (usedBytes, grantedBytes) {
                    const maxBytesGranted = 4 * 1024 * 1024 * 1024;
                    callback(usedBytes, Math.min(grantedBytes, maxBytesGranted));
                };
                return origQuery.call(tStorage, wrappedCb, errCallback);
            };
        }
    } catch (_) {}
})();
