# Devices

Two watches in the first version ([`design/DESIGN.md`](../design/DESIGN.md), section 2). Both have
Connect IQ 5.2, the manifests' `minApiLevel`.

| Watch | Product | Display | Screen |
|:--|:--|:--|:--|
| epix Pro (Gen 2) 47 mm, quatix 7 Pro | `epix2pro47mm` | AMOLED | 416 x 416, the reference |
| fēnix 7X, tactix 7, quatix 7X Solar, Enduro 2 | `fenix7x` | MIP, 64 colours | 280 x 280 |

The list widens after the first version. A new product needs its line in both manifests
(`make check-manifests`), its definition from the SDK manager, and, if its screen is new, a target in
`fonts/resolutions.json` and `make fonts` (`make check-fonts` refuses a product whose screen has no
fonts).

On the fēnix 7X the face uses the screen's 64 colours, picked one by one (`source/utils/Colours.mc`), and
is drawn whole with the wrist down too: a MIP screen has no burn-in and no always-on face of its own.
