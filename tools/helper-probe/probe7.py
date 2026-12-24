"""Round 7 (helpers copied from round 6c): cached board context and the status bar mask.
Round 6: old vs new naming instructions, on Gemma 4 E2B or E4B (argv[2] is a label).
Old = what 0.1.88 asks. New = says what kind of thing it is first (kind, title, purpose), then names
it for that, with the board's name and only short labels from the frame; long text is never fed in."""
import json, os, re, sys, time
import litert_lm
MODEL = sys.argv[1]; LABEL = sys.argv[2] if len(sys.argv) > 2 else "E2B"; HERE = os.path.dirname(os.path.abspath(__file__))
def numbered(lines): return "\n".join(f"{i+1}. {t}" for i, t in enumerate(lines))
VAGUE_RULE = "Never use vague words like collection, space, memories, visual, creative, ideas or board.\n"
# ---- old (0.1.88, HelperPrompts as shipped)
def old_frame_look(close_ups, holds, marks):
    intro = ("These pictures come from one frame on a whiteboard app: first the whole frame, then each picture in it up close." if close_ups > 0
             else "This is one frame from a whiteboard app.")
    holding = f" The frame holds {holds}." if holds else ""
    ask = ("Hand-drawn circles and arrows usually point at the thing the owner cares about. First answer in one sentence: what do the pictures show, and what exactly is inside the hand-drawn circles (a button, a word, an icon, a part of a screen)?"
           if marks else "First answer in one sentence: what does the frame show? Read any words and say what the pictures in it show.")
    return f"{intro}{holding}\n{ask}"
def old_photo_look():
    return ("This is one picture on a whiteboard app. It may be a photo, a screenshot or a drawing.\n"
            "First answer in one sentence: what does the picture show? Read any words in it, and if it's a screenshot, say which app or screen it is.")
def old_ask(texts, holds, avoid, alone, thing):
    s = ""
    if alone: s += f"You name {thing}s on a whiteboard.\n"
    if texts: s += f"Text in the {thing}:\n" + numbered(texts) + "\n"
    if alone and holds: s += f"The {thing} holds {holds}.\n"
    s += f"Write 3 different names for this {thing}, each 2 to 4 words, in sentence case, saying what the {thing} {'is about' if thing == 'frame' else 'shows'}, the way someone would name a folder. "
    s += VAGUE_RULE
    if avoid: s += "Don't repeat these names: " + ", ".join(avoid) + ".\n"
    s += "Reply with exactly 3 lines, one name per line, and nothing else."
    return s
def quoted(about):
    return [q.strip().rstrip(".") for q in re.findall(r'["\u201c]([^"\u201d\n]{8,120})["\u201d]', about) if len(q.split()) >= 4][:3]
# ---- new
def new_look(thing, close_ups, holds, marks):
    if thing == "frame":
        intro = ("These pictures come from one frame on a whiteboard app: first the whole frame, then each picture in it up close." if close_ups > 0
                 else "This is one frame from a whiteboard app.")
    else:
        intro = "This is one picture on a whiteboard app."
    holding = f" The frame holds {holds}." if holds else ""
    marks_line = "\nHand-drawn circles and arrows point at what the owner cares about." if marks else ""
    circled = "Circled: what exactly is inside the hand-drawn circles (a button, a word, an icon, a message; give a message word for word)\n" if marks else ""
    return (f"{intro}{holding}{marks_line}\nIgnore the phone's status bar at the very top (time, battery, weather).\n"
            f"Answer in {5 if marks else 4} short lines:\n"
            "Kind: what kind of thing it is (app screen, website, photo, drawing, diagram, document, notes, or something else)\n"
            "Title: the screen's own title or header, word for word, or none (the phone's status bar with the time, battery and weather is not a title)\n"
            "Purpose: what it is for in a few words; for an app screen, what you do on this screen\n"
            "Details: what sets it apart, in a few words\n" + circled +
            "Don't copy long sentences or paragraphs from it; they are content, not what it is.")
def kind_of(look):
    m = re.search(r"(?im)^\W*kind\W*:\s*(.+)$", look)
    k = (m.group(1) if m else look).lower()
    return "screen" if any(w in k for w in ("screen", "app", "website", "web page", "interface", "screenshot", "ui", "mockup", "wireframe")) else "other"
def sentence_case(name, keep):
    words = name.split()
    if len(words) > 1 and all(w[:1].isupper() for w in words):
        keep_l = {k.lower() for k in keep}
        words = [words[0]] + [w if w.lower() in keep_l else w.lower() for w in words[1:]]
    return " ".join(words)
def context_block(thing, board, context):
    s = ""
    if board: s += f'The board is called "{board}".\n'
    if context:
        s += (f"Other things on this board, nearest first. Use them only to tell which app or project this {thing} belongs to; "
              f"they don't show what this {thing} is:\n" + numbered(context) + "\n")
    return s
def new_ask(thing, labels, long_texts, board, avoid, look="", marks=False, context=()):
    s = context_block(thing, board, list(context))
    if labels: s += f"Short labels in the {thing}:\n" + numbered(labels) + "\n"
    if long_texts: s += f"The {thing} also has {long_texts} longer passage{'s' if long_texts > 1 else ''} of text; that is content, not what the {thing} is.\n"
    if marks:
        s += (f"Write 3 different names for this {thing}, each 2 to 4 words, in sentence case, the way someone would name a folder. "
              f"Name it for what is circled and what that means (for example a problem it shows), not for the drawing or the screen around it. ")
    elif kind_of(look) == "screen":
        s += (f"Write 3 different names for this {thing}, each 2 to 4 words, in sentence case, the way someone would name a folder. "
              f"Say which screen it is, from its title and purpose. Never name it after the content of long text in it. ")
    else:
        s += (f"Write 3 different names for this {thing}, each 2 to 4 words, in sentence case, saying what it shows, the way someone would name a folder. "
              f"Don't put words like photo, picture, image or screen in the names. ")
    if board or context:
        s += (f"If the board or the things on it clearly name the app or project this {thing} belongs to, start one of the names with that name; "
              f"leave it out when this {thing} has nothing to do with them. ")
    s += VAGUE_RULE
    if avoid: s += "Names already used on this board, don't repeat them: " + ", ".join(avoid) + ".\n"
    s += "Reply with exactly 3 lines, one name per line, and nothing else."
    return s
def new_ask_alone(labels, long_texts, holds, board, avoid):
    s = "You name frames on a whiteboard.\n"
    if board: s += f'The board is called "{board}".\n'
    if labels: s += "Text in the frame:\n" + numbered(labels) + "\n"
    if holds: s += f"The frame holds {holds}.\n"
    if long_texts: s += f"The frame also has {long_texts} longer passage{'s' if long_texts > 1 else ''} of text.\n"
    s += "Write 3 different names for this frame, each 2 to 4 words, in sentence case, saying what the frame is about, the way someone would name a folder. " + VAGUE_RULE
    if avoid: s += "Don't repeat these names: " + ", ".join(avoid) + ".\n"
    s += "Reply with exactly 3 lines, one name per line, and nothing else."
    return s
# ---- the app's reader
VAGUE = {"collection","space","memories","memory","moments","visual","creative","ideas","stuff","things","board","gallery","showcase","journey","vibes","inspiration"}
def parse(answer):
    text = "\n".join(l for l in answer.splitlines() if not l.strip().startswith("```"))
    raw = []
    try:
        m = re.search(r"[\[{]", text)
        if m:
            obj = json.loads(text[m.start():text.rfind("]" if text[m.start()] == "[" else "}") + 1])
            raw = obj if isinstance(obj, list) else obj.get("names", [])
            raw = [x for x in raw if isinstance(x, str)]
    except Exception: raw = []
    if not raw:
        raw = [l for l in text.splitlines() if not re.match(r'^\s*[{}\[\]]', l) and not re.search(r'^"?[A-Za-z ]{1,20}"?\s*:', l.strip())]
    out = []
    for r in raw:
        c = re.sub(r"^([-*•]|\d+[.)])\s*", "", r.strip()).strip().strip("\"'*`,.;").strip()
        if len(c) > 40 or sum(ch.isalpha() for ch in c) < 3 or not 1 <= len(c.split()) <= 5 or any(ch in "{}[]<>:=|\\" for ch in c): continue
        if c.lower() in {"json","names","about","name","here are three names","sure"}: continue
        if c.lower() not in [o.lower() for o in out]: out.append(c)
    out.sort(key=lambda n: sum(w in VAGUE for w in n.lower().split()))
    return out[:3]
PLAIN = {"the","and","for","into","this","that","with","your","you","app","can't","cant","from","are","was","not"}
def stems(t): return {w.rstrip("s") for w in re.findall(r"[a-z']+", t.lower()) if len(w) >= 3 and w not in PLAIN}
def best_first(names, words):
    k = stems(" ".join(words))
    return sorted(names, key=lambda n: -len(stems(n) & k)) if k else names
def split_texts(texts):
    """The app's new rule: only short labels go in; longer text is counted, never quoted."""
    return [t for t in texts if len(t.split()) <= 5], sum(1 for t in texts if len(t.split()) > 5)

from PIL import Image, ImageDraw
def masked(name, boxes):
    """The phone's status bar painted over, as the app would for screenshots taken on this phone."""
    im = Image.open(os.path.join(HERE, name)).convert("RGB"); d = ImageDraw.Draw(im)
    for (l, t, r, b) in boxes: d.rectangle((l, t, r, b), fill=(27, 27, 31))
    out = os.path.join("/tmp", "masked_" + name); im.save(out, quality=92); return out
def bar(name, frac=0.062):
    w, h = Image.open(os.path.join(HERE, name)).size
    return masked(name, [(0, 0, w, int(h * frac))])
# Frame 5's whole picture: the two screenshots' status bars (found by eye on the 1061 x 768 render)
F5_BIG_M = masked("frame5_big.jpg", [(44, 50, 456, 78), (601, 76, 1017, 104)])
F5_L_M, F5_R_M = bar("f5_left.jpg"), bar("f5_right.jpg")
P = lambda n: os.path.join(HERE, n)
CTX_A = ['Frame "Vox Motif home", named by the owner', 'Frame "Vox Motif settings", named by the owner',
         'Sticky note: Vox Motif v2: tags, search, export', 'Helper note: app screen, Recordings list, a list of saved voice notes']
USED_A = ["Recording playback screen", "Recording review screen"]
# (case, thing, pictures, holds, marks, board, context, used, instructions)
CASES = [
    ("Vox frame, empty board", "frame", [P("vox_frame.jpg")], "a picture", False, "", [], [], "new"),
    ("Vox frame, Vox board context", "frame", [P("vox_frame.jpg")], "a picture", False, "Board 3", CTX_A, [], "new"),
    ("Vox frame, Vox board context, board named Vox Motif", "frame", [P("vox_frame.jpg")], "a picture", False, "Vox Motif", CTX_A, [], "new"),
    ("Vox frame, context + names already used", "frame", [P("vox_frame.jpg")], "a picture", False, "Board 3", CTX_A, USED_A, "new"),
    ("Dog photo, no context", "picture", [P("dog.jpg")], "", False, "", [], [], "new"),
    ("Dog photo, Vox board context", "picture", [P("dog.jpg")], "", False, "Board 3", CTX_A, [], "new"),
    ("Valley photo, no context", "picture", [P("valley.jpg")], "", False, "", [], [], "new"),
    ("Valley photo, Vox board context", "picture", [P("valley.jpg")], "", False, "Board 3", CTX_A, [], "new"),
    ("Desk photo, no context", "picture", [P("desk.jpg")], "", False, "", [], [], "new"),
    ("Desk photo, Vox board context", "picture", [P("desk.jpg")], "", False, "Board 3", CTX_A, [], "new"),
    ("Frame 5 left screenshot, status bar as is", "picture", [P("f5_left.jpg")], "", True, "", [], [], "new"),
    ("Frame 5 left screenshot, status bar hidden", "picture", [F5_L_M], "", True, "", [], [], "new"),
    ("Frame 5 left screenshot, status bar hidden, old instructions", "picture", [F5_L_M], "", False, "", [], [], "old"),
    ("Frame 5, status bar as is", "frame", [P("frame5_big.jpg"), P("f5_left.jpg"), P("f5_right.jpg")], "2 pictures and 2 hand-drawn marks", True, "", [], [], "new"),
    ("Frame 5, status bar hidden", "frame", [F5_BIG_M, F5_L_M, F5_R_M], "2 pictures and 2 hand-drawn marks", True, "", [], [], "new"),
    ("Frame 5, status bar hidden, old instructions", "frame", [F5_BIG_M, F5_L_M, F5_R_M], "2 pictures and 2 hand-drawn marks", True, "", [], [], "old"),
]
def text_of(resp):
    return "".join(c.get("text", "") for c in resp.get("content", []) if isinstance(c, dict)) if isinstance(resp, dict) else str(resp)
out = []
with litert_lm.Engine(MODEL, backend=litert_lm.Backend.CPU(), vision_backend=litert_lm.Backend.CPU(), max_num_images=4) as engine:
    for case, thing, paths, holds, marks, board, ctx, used, version in CASES:
        for rep in range(2):
            t = time.time()
            with engine.create_conversation() as conv:
                if version == "old":
                    first = old_frame_look(len(paths) - 1, holds, marks) if thing == "frame" else old_photo_look()
                    look = text_of(conv.send_message(litert_lm.Contents.of(*[litert_lm.Content.ImageFile(p) for p in paths], first)))
                    t2 = time.time()
                    w = quoted(look)
                    answer = text_of(conv.send_message(old_ask([] if thing == "frame" else w, holds, used, False, thing)))
                    chips = best_first(parse(answer), w)
                else:
                    look = text_of(conv.send_message(litert_lm.Contents.of(*[litert_lm.Content.ImageFile(p) for p in paths], new_look(thing, len(paths) - 1, holds, marks))))
                    t2 = time.time()
                    answer = text_of(conv.send_message(new_ask(thing, [], 0, board, used, look, marks, ctx)))
                    chips = [sentence_case(c, ["Vox", "Motif"] + (board.split() if board else [])) for c in parse(answer)]
                    m = re.search(r"(?im)^\W*circled\W*:\s*(.+)$", look)
                    if m: chips = best_first(chips, [m.group(1)])
            rec = {"case": case, "rep": rep, "version": version, "look_s": round(t2 - t, 1), "ask_s": round(time.time() - t2, 1), "look": look, "answer": answer, "chips": chips}
            out.append(rec)
            print(f"=== {case} | try {rep + 1} | look {rec['look_s']}s, names {rec['ask_s']}s\nLOOK: {look}\nANSWER: {answer!r}\nCHIPS: {chips}\n", flush=True)
print("RAWJSON-BEGIN"); print(json.dumps(out)); print("RAWJSON-END")
