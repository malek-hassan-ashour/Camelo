/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 *
 * Adapted from kkapsner/CanvasBlocker
 * Upstream repository: https://github.com/kkapsner/CanvasBlocker
 * Pinned commit: c813333ba94a435d3c164b17320821531834285a
 * Adapted files:
 *   - lib/modifiedDOMRectAPI.js
 *   - lib/modifiedTextMetricsAPI.js
 *
 * Scope: Executed ONLY in CAMELO STRICT mode for non-allowlisted websites.
 * Kept as a separate file from Apache-2.0 modules to preserve MPL-2.0 file-level copyleft.
 * Does NOT duplicate any API already hooked by ddg_core_protections.js.
 */
(function () {
    'use strict';

    if (globalThis.__cameloFpStrictRectsInstalled) {
        return;
    }

    const config = globalThis.__cameloFpConfig;
    if (!config || config.mode !== 'STRICT') {
        return;
    }

    const rawHost = (globalThis.location && typeof globalThis.location.hostname === 'string')
        ? globalThis.location.hostname.toLowerCase().replace(/\.$/, '').replace(/^www\./, '')
        : '';

    if (rawHost && Array.isArray(config.allowlist)) {
        for (let i = 0; i < config.allowlist.length; i++) {
            const raw = config.allowlist[i];
            if (typeof raw !== 'string') continue;
            const entry = raw.toLowerCase().trim().replace(/\.$/, '').replace(/^www\./, '');
            if (entry && (rawHost === entry || rawHost.endsWith('.' + entry))) {
                return;
            }
        }
    }

    globalThis.__cameloFpStrictRectsInstalled = true;

    const sessionKey = typeof config.sessionKey === 'string' && config.sessionKey.length > 0
        ? config.sessionKey
        : 'camelo-session';

    // Deterministic per-session + per-domain + per-channel 32-bit unsigned RNG.
    function deriveUint32(salt, index) {
        if (typeof globalThis.__cameloFpKeyedHex === 'function') {
            const hex = globalThis.__cameloFpKeyedHex(salt, index);
            return parseInt(hex.slice(0, 8), 16) >>> 0;
        }
        let h = 2166136261 >>> 0;
        const input = sessionKey + '|' + rawHost + '|' + salt + '|' + index;
        for (let i = 0; i < input.length; i++) {
            h ^= input.charCodeAt(i);
            h = Math.imul(h, 16777619) >>> 0;
        }
        return h >>> 0;
    }

    const VALUE_CACHE_INDICES = { X: 0, Y: 1, WIDTH: 2, HEIGHT: 3, OTHER: 4 };
    const valueCache = [Object.create(null), Object.create(null), Object.create(null), Object.create(null), Object.create(null)];
    const rectCache = Object.create(null);
    const registeredRects = new WeakMap();

    function floatKey(value) {
        return String(value);
    }

    // Matches CanvasBlocker's perturbation rule: integer coordinates stay exact;
    // fractional coordinates receive deterministic sub-pixel noise in [-0.005, +0.005].
    function getFakeValue(value, cacheIndex, salt) {
        if (typeof value !== 'number' || !Number.isFinite(value)) {
            return value;
        }
        const cache = valueCache[cacheIndex];
        const key = floatKey(value);
        if (Object.prototype.hasOwnProperty.call(cache, key)) {
            return cache[key];
        }
        if (value % 1 === 0) {
            cache[key] = value;
            return value;
        }
        const rngVal = deriveUint32(salt, cacheIndex);
        const fakedValue = value + 0.01 * (rngVal / 0xffffffff - 0.5);
        cache[key] = fakedValue;
        cache[floatKey(fakedValue)] = fakedValue;
        return fakedValue;
    }

    function computeFakeRect(rect) {
        const key = rect.x + '|' + rect.y + '|' + rect.width + '|' + rect.height;
        if (Object.prototype.hasOwnProperty.call(rectCache, key)) {
            return rectCache[key];
        }
        const fx = getFakeValue(rect.x, VALUE_CACHE_INDICES.X, 'domrect');
        const fy = getFakeValue(rect.y, VALUE_CACHE_INDICES.Y, 'domrect');
        const fw = getFakeValue(rect.width, VALUE_CACHE_INDICES.WIDTH, 'domrect');
        const fh = getFakeValue(rect.height, VALUE_CACHE_INDICES.HEIGHT, 'domrect');
        const fake = {
            x: fx,
            y: fy,
            width: fw,
            height: fh,
            left: fw >= 0 ? fx : fx + fw,
            right: fw >= 0 ? fx + fw : fx,
            top: fh >= 0 ? fy : fy + fh,
            bottom: fh >= 0 ? fy + fh : fy,
        };
        rectCache[key] = fake;
        return fake;
    }

    function registerRect(rect) {
        if (!rect || (typeof rect !== 'object')) return rect;
        try {
            registeredRects.set(rect, true);
        } catch (_) {}
        return rect;
    }

    // -------------------------------------------------------------------------
    // 1. DOMRect / ClientRects API (from CanvasBlocker lib/modifiedDOMRectAPI.js)
    // -------------------------------------------------------------------------
    try {
        const rectMethods = [
            { ctor: globalThis.Element, name: 'getBoundingClientRect', list: false },
            { ctor: globalThis.Element, name: 'getClientRects', list: true },
            { ctor: globalThis.Range, name: 'getBoundingClientRect', list: false },
            { ctor: globalThis.Range, name: 'getClientRects', list: true },
            { ctor: globalThis.SVGGraphicsElement, name: 'getBBox', list: false },
        ];

        for (const spec of rectMethods) {
            if (!spec.ctor || !spec.ctor.prototype) continue;
            const desc = Object.getOwnPropertyDescriptor(spec.ctor.prototype, spec.name);
            if (!desc || typeof desc.value !== 'function') continue;
            const nativeFn = desc.value;
            Object.defineProperty(spec.ctor.prototype, spec.name, {
                value: function () {
                    const ret = Reflect.apply(nativeFn, this, arguments);
                    if (spec.list && ret && typeof ret.length === 'number') {
                        for (let i = 0; i < ret.length; i++) {
                            registerRect(ret[i]);
                        }
                    } else if (ret) {
                        registerRect(ret);
                    }
                    return ret;
                },
                writable: desc.writable,
                enumerable: desc.enumerable,
                configurable: desc.configurable,
            });
        }

        const rectProtos = [];
        if (globalThis.DOMRectReadOnly && globalThis.DOMRectReadOnly.prototype) {
            rectProtos.push(globalThis.DOMRectReadOnly.prototype);
        }
        if (globalThis.DOMRect && globalThis.DOMRect.prototype) {
            rectProtos.push(globalThis.DOMRect.prototype);
        }
        if (globalThis.SVGRect && globalThis.SVGRect.prototype) {
            rectProtos.push(globalThis.SVGRect.prototype);
        }

        const rectProps = ['x', 'y', 'width', 'height', 'left', 'right', 'top', 'bottom'];
        for (const proto of rectProtos) {
            const origGetters = Object.create(null);
            for (const prop of rectProps) {
                const desc = Object.getOwnPropertyDescriptor(proto, prop);
                if (desc && typeof desc.get === 'function') {
                    origGetters[prop] = desc.get;
                }
            }
            for (const prop of rectProps) {
                const desc = Object.getOwnPropertyDescriptor(proto, prop);
                if (!desc || typeof desc.get !== 'function' || desc.configurable === false) continue;
                const origGet = origGetters[prop];
                Object.defineProperty(proto, prop, {
                    get: function () {
                        if (!registeredRects.has(this)) {
                            return origGet.call(this);
                        }
                        const read = function (name, target) {
                            if (origGetters[name]) return origGetters[name].call(target);
                            return target[name];
                        };
                        const raw = {
                            x: read('x', this),
                            y: read('y', this),
                            width: read('width', this),
                            height: read('height', this),
                        };
                        return computeFakeRect(raw)[prop];
                    },
                    set: desc.set,
                    enumerable: desc.enumerable,
                    configurable: true,
                });
            }
        }
    } catch (_) {}

    // -------------------------------------------------------------------------
    // 2. TextMetrics API (from CanvasBlocker lib/modifiedTextMetricsAPI.js)
    // -------------------------------------------------------------------------
    try {
        if (globalThis.TextMetrics && globalThis.TextMetrics.prototype) {
            const tmProto = globalThis.TextMetrics.prototype;
            const textMetricsProps = [
                ['width', VALUE_CACHE_INDICES.WIDTH],
                ['actualBoundingBoxAscent', VALUE_CACHE_INDICES.OTHER],
                ['actualBoundingBoxDescent', VALUE_CACHE_INDICES.OTHER],
                ['actualBoundingBoxLeft', VALUE_CACHE_INDICES.OTHER],
                ['actualBoundingBoxRight', VALUE_CACHE_INDICES.OTHER],
                ['alphabeticBaseline', VALUE_CACHE_INDICES.OTHER],
                ['emHeightAscent', VALUE_CACHE_INDICES.OTHER],
                ['emHeightDescent', VALUE_CACHE_INDICES.OTHER],
                ['fontBoundingBoxAscent', VALUE_CACHE_INDICES.OTHER],
                ['fontBoundingBoxDescent', VALUE_CACHE_INDICES.OTHER],
                ['hangingBaseline', VALUE_CACHE_INDICES.OTHER],
                ['ideographicBaseline', VALUE_CACHE_INDICES.OTHER],
            ];
            for (const pair of textMetricsProps) {
                const propName = pair[0];
                const cacheIdx = pair[1];
                const desc = Object.getOwnPropertyDescriptor(tmProto, propName);
                if (!desc || typeof desc.get !== 'function' || desc.configurable === false) continue;
                const origGet = desc.get;
                Object.defineProperty(tmProto, propName, {
                    get: function () {
                        const originalValue = origGet.call(this);
                        return getFakeValue(originalValue, cacheIdx, 'textmetrics');
                    },
                    enumerable: desc.enumerable,
                    configurable: true,
                });
            }
        }
    } catch (_) {}
})();
