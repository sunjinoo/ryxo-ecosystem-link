# Hearing Lisa on your own machine

This is the shortest honest path to a real Egyptian-Arabic sample from NAMAA-Egyptian-TTS.
It has not been possible to produce the sample on the build machine: it has 1.9 GB of RAM and the model
needs more than that before it even maps its weights (see the measurements at the end).

## What you need

- A 64-bit Windows 10/11 or Linux machine with **8 GB of RAM or more** (16 GB is comfortable), and about
  **9 GB of free disk**: 3.2 GB for the model files, about 1.6 GB for the Python runtime, and room to unpack.
- Python **3.10 or newer**, 64-bit.
- No graphics card is required. Nothing in this model needs one.

## Step 1 - the model files

In RYXO: **Components → Lisa's Egyptian voice (NAMAA) → Download and install**.
The app fetches the six required files and checks each against the publisher's own SHA-256 before keeping it:

| file | bytes | from |
| --- | --- | --- |
| t3_mtl23ls_v2.safetensors | 2,143,989,752 | NAMAA-Space/NAMAA-Egyptian-TTS |
| s3gen.pt | 1,057,165,844 | ResembleAI/chatterbox |
| ve.pt | 5,698,626 | ResembleAI/chatterbox |
| conds.pt | 107,374 | ResembleAI/chatterbox |
| grapheme_mtl_merged_expanded_v1.json | 69,989 | ResembleAI/chatterbox |
| tokenizer.json | 25,470 | ResembleAI/chatterbox |

Total 3,208,977,218 bytes.

## Step 2 - the Python runtime

Open a terminal in the folder where you keep the model files and run, in order:

```
python -m venv venv
venv\Scripts\activate            (Windows)   or   . venv/bin/activate   (Linux)
pip install torch==2.6.0 torchaudio==2.6.0
pip install numpy<2 librosa==0.11.0 s3tokenizer transformers==5.2.0 diffusers==0.29.0 conformer==0.3.2 safetensors==0.5.3 pyloudnorm omegaconf pykakasi==2.3.0 resemble-perth
pip install --no-deps chatterbox-tts==0.1.7
```

One note on the licence, because it matters: `pykakasi` is GPL-3.0-or-later and is installed **on your machine**,
not shipped inside RYXO. RYXO must never bundle it.

## Step 3 - speak a sentence

Save this as `speak.py` beside the model folder, then run `python speak.py`:

```python
import torch, torchaudio as ta
from chatterbox import mtl_tts

torch.set_num_threads(4)
model = mtl_tts.ChatterboxMultilingualTTS.from_local("namaa-model", device="cpu")
for i, text in enumerate([
    "أهلاً يا محمد، أنا ليزا. إيه اللي تحب نعمله النهاردة؟",
    "أنا سبت الشغل و راجع دلوقتي على طول.",
    "الملف اتحفظ في فولدر Documents، وفيه 3 نسخ احتياطية.",
]):
    wav = model.generate(text, language_id="ar")
    ta.save(f"sample-{i+1}.wav", wav, model.sr)
    print("wrote", f"sample-{i+1}.wav")
```

The third sentence is there on purpose: it mixes Arabic with an English folder name and a digit, which is exactly
where the model's own card says it can stumble. Judge the ق, the rhythm and the mixed sentence yourself.

## What was measured on the build machine

| measurement | result |
| --- | --- |
| downloading and verifying all six files | passed, every checksum matched |
| Python runtime installed | 1.6 GB, Python 3.10.12, torch 2.6.0+cpu |
| importing torch, torchaudio, chatterbox | 3.08 s, 506 MB resident |
| loading the model | failed: the kernel's out-of-memory killer stopped it at 1,668,580 kB resident on a 1,982 MB machine with no swap |
| memory-mapping the 2,143,989,752-byte weights file | failed: "unable to mmap 2143989752 bytes ... Cannot allocate memory" |

No audio was produced here, so there is no sample file in this folder. Anything claiming a load time, a generation
time or a sample rate from this machine would be invented.
