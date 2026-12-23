"""Runs Gemma 4 E2B (LiteRT-LM, CPU) on frame pictures with Cudo's name prompts and prints the raw answers."""
import json, os, re, sys, time
import litert_lm

MODEL = sys.argv[1]
HERE = os.path.dirname(os.path.abspath(__file__))

def numbered(lines): return "\n".join(f"{i+1}. {t}" for i, t in enumerate(lines))

LOOK = ("The picture shows the frame as it looks on the board. Look closely: read any words in it, notice what the pictures "
        "inside show (for example app screens, a chart, a room, people) and what any hand-drawn circles or arrows point at.\n")

def p_current(texts, picture, holds):
    s = "Name a frame on a whiteboard. The name should tell its owner at a glance what this frame is about, like a folder name.\n"
    if picture: s += LOOK
    if texts: s += "Text in the frame:\n" + numbered(texts) + "\n"
    if holds: s += f"The frame holds {holds}.\n"
    s += ('First say in one short sentence what the frame is about. Then give 3 names, each 2 to 4 words, in sentence case, specific to this frame, '
          'like "Undo button feedback" or "Login screen bugs". Don\'t use vague words like collection, space, memories, visual, creative or ideas.\n'
          'Answer with JSON only: {"about":"...","names":["...","...","..."]}')
    return s

def p_lines(texts, picture, holds):
    s = "You name frames on a whiteboard. A good name says what the frame is about, like a folder name.\n"
    if picture: s += LOOK
    if texts: s += "Text in the frame:\n" + numbered(texts) + "\n"
    if holds: s += f"The frame holds {holds}.\n"
    s += ('Write 3 different names for this frame, each 2 to 4 words, in sentence case, specific to what is in it, like "Undo button feedback" or "Login screen bugs". '
          'Never use vague words like collection, space, memories, visual, creative or ideas.\n'
          'Reply with exactly 3 lines, one name per line, and nothing else: no numbers, no quotes, no other words.')
    return s

def p_array(texts, picture, holds):
    s = "Name a frame on a whiteboard so its owner knows at a glance what it is about.\n"
    if picture: s += LOOK
    if texts: s += "Text in the frame:\n" + numbered(texts) + "\n"
    if holds: s += f"The frame holds {holds}.\n"
    s += ('Give 3 specific names, each 2 to 4 words, in sentence case, like "Undo button feedback". No vague words like collection, space, memories, visual, creative or ideas.\n'
          'Answer with only a JSON array of 3 strings, like ["Name one","Name two","Name three"].')
    return s

STICKIES = ["Faster checkout", "Dark mode", "Offline maps", "Price too high", "Onboarding is long", "Widgets", "Share to friends", "Login fails", "Cheaper plan"]
CASES = [
    ("frame5", "frame5.jpg", [], "2 pictures and 2 hand-drawn marks"),
    ("photos", "photos.jpg", [], "a picture"),
    ("stickies-words", None, STICKIES, ""),
    ("stickies-picture", "stickies.jpg", STICKIES, ""),
    ("phone-words", None, ["Profile", "Name", "Place", "Bio goes here"], "2 shapes"),
    ("phone-picture", "textframe.jpg", ["Profile", "Name", "Place", "Bio goes here"], "2 shapes"),
]
PROMPTS = [("current", p_current), ("lines", p_lines), ("array", p_array)]
RUNS = int(os.environ.get("RUNS", "3"))

def text_of(resp):
    if isinstance(resp, dict):
        return "".join(c.get("text", "") for c in resp.get("content", []) if isinstance(c, dict))
    return str(resp)

def conversation(engine):
    try:
        return engine.create_conversation(sampler_config=litert_lm.SamplerConfig(top_k=40, top_p=0.95, temperature=0.7))
    except Exception as e:
        print("sampler config not taken:", repr(e)[:200], flush=True)
        return engine.create_conversation()

out = []
print("litert_lm:", [n for n in dir(litert_lm) if not n.startswith("_")], flush=True)
t0 = time.time()
with litert_lm.Engine(MODEL, backend=litert_lm.Backend.CPU(), vision_backend=litert_lm.Backend.CPU()) as engine:
    print(f"engine ready in {time.time()-t0:.1f}s", flush=True)
    for case, img, texts, holds in CASES:
        for pname, fn in PROMPTS:
            prompt = fn(texts, img is not None, holds)
            for r in range(RUNS):
                t = time.time()
                try:
                    with conversation(engine) as conv:
                        parts = ([litert_lm.Content.ImageFile(os.path.join(HERE, img))] if img else []) + [prompt]
                        resp = conv.send_message(litert_lm.Contents.of(*parts))
                    raw = text_of(resp)
                except Exception as e:
                    raw = "ERROR " + repr(e)
                dt = time.time() - t
                out.append({"case": case, "prompt": pname, "run": r, "seconds": round(dt, 1), "raw": raw})
                print(f"=== {case} | {pname} | run {r} | {dt:.1f}s\n{raw}\n", flush=True)
with open(os.path.join(HERE, "out.json"), "w") as f:
    json.dump(out, f, indent=1)
print("RAWJSON-BEGIN"); print(json.dumps(out)); print("RAWJSON-END")
