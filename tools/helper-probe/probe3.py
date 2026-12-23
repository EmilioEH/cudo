"""Round 3: Frame 5 only. Whole frame vs. each picture cropped out, plain vs. pointed questions about the marks."""
import json, os, sys, time
import litert_lm
MODEL = sys.argv[1]; HERE = os.path.dirname(os.path.abspath(__file__))
def img(n): return litert_lm.Content.ImageFile(os.path.join(HERE, n))
def text_of(resp):
    return "".join(c.get("text", "") for c in resp.get("content", []) if isinstance(c, dict)) if isinstance(resp, dict) else str(resp)
RULES = ("Write 3 different names for this frame, each 2 to 4 words, in sentence case, saying what the frame is about, the way someone would name a folder. "
         "Never use vague words like collection, space, memories, visual, creative, ideas or board.\n"
         "Reply with exactly 3 lines, one name per line, and nothing else.")
INTRO_ONE = "This is one frame from a whiteboard app. It holds 2 pictures and 2 hand-drawn marks.\n"
INTRO_MANY = ("These pictures come from one frame on a whiteboard app: first the whole frame, then each picture in it up close. "
              "The frame holds 2 pictures and 2 hand-drawn marks.\n")
ASK_MARKS = ("Hand-drawn circles and arrows usually point at the thing the owner cares about. First answer in one sentence: what do the pictures show, "
             "and what exactly is inside the hand-drawn circles (a button, a word, an icon, a part of a screen)?")
VARIANTS = [
    ("whole-plain", ["frame5_big.jpg"], [INTRO_ONE + "Look closely at what the pictures show and what any hand-drawn circles or arrows point at.\n" + RULES]),
    ("whole-marks-2turn", ["frame5_big.jpg"], [INTRO_ONE + ASK_MARKS, RULES]),
    ("many-plain", ["frame5_big.jpg", "f5_left.jpg", "f5_right.jpg"], [INTRO_MANY + "Look closely at what the pictures show and what any hand-drawn circles or arrows point at.\n" + RULES]),
    ("many-marks-2turn", ["frame5_big.jpg", "f5_left.jpg", "f5_right.jpg"], [INTRO_MANY + ASK_MARKS, RULES]),
    ("crops-marks-2turn", ["f5_left.jpg", "f5_right.jpg"], [INTRO_MANY.replace("first the whole frame, then each picture in it up close", "each picture in it up close") + ASK_MARKS, RULES]),
]
out = []
with litert_lm.Engine(MODEL, backend=litert_lm.Backend.CPU(), vision_backend=litert_lm.Backend.CPU(), max_num_images=4) as engine:
    for name, imgs, turns in VARIANTS:
        for r in range(2):
            t = time.time(); answers = []
            try:
                with engine.create_conversation() as conv:
                    for k, turn in enumerate(turns):
                        parts = ([img(i) for i in imgs] if k == 0 else []) + [turn]
                        answers.append(text_of(conv.send_message(litert_lm.Contents.of(*parts))))
            except Exception as e:
                answers.append("ERROR " + repr(e))
            out.append({"variant": name, "run": r, "seconds": round(time.time() - t, 1), "answers": answers})
            print(f"=== {name} | run {r} | {time.time()-t:.1f}s\n" + "\n---\n".join(answers) + "\n", flush=True)
print("RAWJSON-BEGIN"); print(json.dumps(out)); print("RAWJSON-END")
