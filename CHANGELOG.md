# Changelog

## 0.1.0 (not released yet)

- First version: `Devalue.stringify`, `Devalue.parse` and `Devalue.unflatten`
  for the devalue 6 format, byte for byte the same as devalue 6.0.4.
- Types for every JavaScript value devalue writes (`Js.UNDEFINED`, `Js.HOLE`,
  `JsMap`, `JsSet`, `JsRegExp`, `JsUrl`, `UrlSearchParams`, `Boxed`,
  `NullObject`, `SparseArray`, `TypedArray`, `ArrayBuffer`, `Temporal`,
  `JsDate`); `BigInteger` and `Instant` for bigints and dates.
- Reducers and revivers for custom types.
