"""Round 2: describe-then-name, no copied examples, a bigger picture, and a refresh that avoids earlier names."""
import json, os, sys, time
import litert_lm

MODEL = sys.argv[1]
HERE = os.path.dirname(os.path.abspath(__file__))
def numbered(lines): return "\n".join(f"{i+1}. {t}" for i, t in enumerate(lines))

DESCRIBE = ("This is a picture of one frame from a whiteboard app. In two short sentences, say what it shows: read any words, say what the "
            "pictures inside show, and what any hand-drawn circles or arrows point at.")

def name_rules(avoid):
    s = ("Write 3 different names for this frame, each 2 to 4 words, in sentence case. Each name must say what this frame is about, "
         "using the main subject you see, the way someone would name a folder. Never use vague words like collection, space, memories, visual, creative, ideas or board.\n")
    if avoid: s += "Don't repeat these names: " + ", ".join(avoid) + ".\n"
    s += "Reply with exactly 3 lines, one name per line, and nothing else: no numbers, no quotes, no other words."
    return s

def text_part(texts, holds):
    s = ""
    if texts: s += "Text in the frame:\n" + numbered(texts) + "\n"
    if holds: s += f"The frame holds {holds}.\n"
    return s

STICKIES = ["Faster checkout", "Dark mode", "Offline maps", "Price too high", "Onboarding is long", "Widgets", "Share to friends", "Login fails", "Cheaper plan"]
CASES = [
    ("frame5", "frame5.jpg", [], "2 pictures and 2 hand-drawn marks"),
    ("frame5-big", "frame5_big.jpg", [], "2 pictures and 2 hand-drawn marks"),
    ("photos", "photos.jpg", [], "a picture"),
    ("stickies-words", None, STICKIES, ""),
    ("phone-words", None, ["Profile", "Name", "Place", "Bio goes here"], "2 shapes"),
    ("phone-picture", "textframe.jpg", ["Profile", "Name", "Place", "Bio goes here"], "2 shapes"),
]

def text_of(resp):
    if isinstance(resp, dict):
        return "".join(c.get("text", "") for c in resp.get("content", []) if isinstance(c, dict))
    return str(resp)

out = []
with litert_lm.Engine(MODEL, backend=litert_lm.Backend.CPU(), vision_backend=litert_lm.Backend.CPU()) as engine:
    for case, img, texts, holds in CASES:
        avoid = []
        for r in range(3):
            t = time.time()
            about = ""
            try:
                with engine.create_conversation() as conv:
                    if img:
                        about = text_of(conv.send_message(litert_lm.Contents.of(litert_lm.Content.ImageFile(os.path.join(HERE, img)), DESCRIBE)))
                        raw = text_of(conv.send_message(text_part(texts, holds) + name_rules(avoid)))
                    else:
                        raw = text_of(conv.send_message("You name frames on a whiteboard.\n" + text_part(texts, holds) + name_rules(avoid)))
            except Exception as e:
                raw = "ERROR " + repr(e)
            dt = time.time() - t
            names = [l.strip() for l in raw.splitlines() if l.strip()][:3]
            avoid += names
            out.append({"case": case, "run": r, "seconds": round(dt, 1), "about": about, "raw": raw})
            print(f"=== {case} | run {r} (refresh {r}) | {dt:.1f}s\nABOUT: {about}\nNAMES:\n{raw}\n", flush=True)
print("RAWJSON-BEGIN"); print(json.dumps(out)); print("RAWJSON-END")
