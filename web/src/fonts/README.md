# Fonts

`InterVariable-latin.woff2` is [Inter](https://github.com/rsms/inter) v4.1 (`web/InterVariable.woff2`
from `Inter-4.1.zip`, sha256 `9883fdd4a49d4fb66bd8177ba6625ef9a64aa45899767dde3d36aa425756b11e`),
subset to the Google Fonts "latin" range with every OpenType feature kept, so `cv11` and `ss01`
work (ADR 0001 item 11, ADR 0002). Licence: SIL OFL 1.1 (`Inter-LICENSE.txt`).

Regenerate with fontTools:

```bash
pyftsubset InterVariable.woff2 --flavor=woff2 --layout-features='*' \
  --unicodes="U+0000-00FF,U+0131,U+0152-0153,U+02BB-02BC,U+02C6,U+02DA,U+02DC,U+0304,U+0308,U+0329,U+2000-206F,U+20AC,U+2122,U+2191,U+2193,U+2212,U+2215,U+FEFF,U+FFFD" \
  --output-file=InterVariable-latin.woff2
```
