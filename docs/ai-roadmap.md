# Making the AI better, with free and open parts only

Nothing here has been trained yet. Each step lists what decides whether it ships.

## Hindi and English reading

The app uses Tesseract's `best_int` files, which cannot be trained further. Start from the `tessdata_best` files (Apache-2.0).

1. Collect at least 300 lines that fail today: labels, bills, notices, simple signs. Use only pictures you took or that carry an open licence. Remove names, numbers and faces.
2. For each line save `name.tif` and `name.gt.txt`.
3. Train with the official `tesstrain` project:

```
git clone https://github.com/tesseract-ocr/tesstrain && cd tesstrain
mkdir -p data/pbhin-ground-truth     # put the .tif and .gt.txt files here
make training MODEL_NAME=pbhin START_MODEL=hin TESSDATA=/path/to/tessdata_best MAX_ITERATIONS=3000 RATIO_TRAIN=0.9
combine_tessdata -c data/pbhin.traineddata      # makes the small integer version
gzip -9n data/pbhin.traineddata
```

**Ships only if** errors on the new lines fall by a third or more, the 18 clean test pages stay at 1% or less, and the packed file stays under 2.5 MB.

## Background remover

Teach the present small model (U2-Netp) from a larger one, on a computer with a graphics chip.

1. Take 5,000 or more photos with an open licence.
2. Let a larger model with an MIT or Apache-2.0 licence make the masks. Read the licence of its weights, not only of its code.
3. Train U2-Netp on those masks, at 320 x 320, mixing in the original training goal so that it does not forget.
4. Export to ONNX with 16-bit weights.

**Ships only if** edges are better on hair, glass and wheels in the test photos, nothing else gets worse, and the file stays under 5 MB.

## Optional Pro packs

A pack is a larger model that a person downloads on purpose.

- It is offered only when the AI speed test found a real graphics chip that was faster than the processor, and the device reports 6 GB or more.
- It goes into the same `pb-lib` store, with its size and SHA-256 in `PB_S`, so checking, repair and Clear AI cache work without new code.
- Its licence goes into `assets/LICENSES.txt` in the same commit. MIT, BSD and Apache-2.0 are accepted. GPL, AGPL, "research only" and "non-commercial" are not.
- It is never part of the APK or the first download.

No pack is included: no model was tested that earns the extra download yet.
