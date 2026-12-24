"""Round 6: old vs new naming instructions, on Gemma 4 E2B or E4B (argv[2] is a label).
Old = what 0.1.88 asks. New = says what kind of thing it is first (kind, title, purpose), then names
it for that, with the board's name and only short labels from the frame; long text is never fed in."""
import json, os, re, sys, time
import litert_lm
MODEL = sys.argv[1]; LABEL = sys.argv[2]; HERE = os.path.dirname(os.path.abspath(__file__))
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
def new_ask(thing, labels, long_texts, board, avoid, look="", marks=False):
    s = ""
    if board: s += f'The board is called "{board}".\n'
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
    s += VAGUE_RULE
    if avoid: s += "Don't repeat these names: " + ", ".join(avoid) + ".\n"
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
STICKIES = ["Faster checkout", "Dark mode", "Offline maps", "Price too high", "Onboarding is long", "Widgets", "Share to friends", "Login fails", "Cheaper plan"]
VOX_TEXT = ["Recording", "0:07", "The color of the sunset over the Pacific Rim evokes a deep sense of awe and quiet solitude. It reminds me of the vastness of the ocean and", "Mark", "Pause", "Stop", "Phone", "Source"]
# (case, kind, pictures, words, holds, marks, board)
CASES = [
    ("Vox frame, picture only", "frame", ["vox_frame.jpg"], [], "a picture", False, ""),
    ("Vox frame, picture only, board named", "frame", ["vox_frame.jpg"], [], "a picture", False, "Vox Motif"),
    ("Vox frame, words as text items", "frame", ["vox_frame.jpg"], VOX_TEXT, "a picture", False, ""),
    ("Vox screenshot as a photo", "picture", ["vox_frame.jpg"], [], "", False, ""),
    ("Frame 5", "frame", ["frame5_big.jpg", "f5_left.jpg", "f5_right.jpg"], [], "2 pictures and 2 hand-drawn marks", True, ""),
    ("Stickies (words only)", "frame", [], STICKIES, "", False, ""),
    ("Phone mockup (words)", "frame", [], ["Profile", "Name", "Place", "Bio goes here"], "2 shapes", False, ""),
    ("Collage photo", "picture", ["photos.jpg"], [], "", False, ""),
    ("Screenshot photo (Frame 5 left)", "picture", ["f5_left.jpg"], [], "", True, ""),
    ("Dog photo", "picture", ["dog.jpg"], [], "", False, ""),
    ("Valley photo", "picture", ["valley.jpg"], [], "", False, ""),
    ("Desk photo", "picture", ["desk.jpg"], [], "", False, ""),
]
def text_of(resp):
    return "".join(c.get("text", "") for c in resp.get("content", []) if isinstance(c, dict)) if isinstance(resp, dict) else str(resp)
out = []
with litert_lm.Engine(MODEL, backend=litert_lm.Backend.CPU(), vision_backend=litert_lm.Backend.CPU(), max_num_images=4) as engine:
    for case, thing, pics, words, holds, marks, board in CASES:
        for version in ("old", "new"):
            if version == "old" and case.endswith("board named"): continue
            t = time.time(); look = ""
            paths = [os.path.join(HERE, p) for p in pics]
            if any(not os.path.isfile(p) for p in paths): print("MISSING", case); continue
            with engine.create_conversation() as conv:
                if version == "old":
                    if not pics:
                        answer = text_of(conv.send_message(old_ask(words, holds, [], True, "frame")))
                    else:
                        first = old_frame_look(len(pics) - 1, holds, marks) if thing == "frame" else old_photo_look()
                        look = text_of(conv.send_message(litert_lm.Contents.of(*[litert_lm.Content.ImageFile(p) for p in paths], first)))
                        w = words if thing == "frame" else quoted(look)
                        answer = text_of(conv.send_message(old_ask(w, holds, [], False, thing)))
                else:
                    labels, longs = split_texts(words)
                    if not pics:
                        answer = text_of(conv.send_message(new_ask_alone(labels, longs, holds, board, [])))
                    else:
                        look = text_of(conv.send_message(litert_lm.Contents.of(*[litert_lm.Content.ImageFile(p) for p in paths], new_look(thing, len(pics) - 1, holds, marks))))
                        answer = text_of(conv.send_message(new_ask(thing, labels, longs, board, [], look, marks)))
            chips = parse(answer)
            if version == "new":
                chips = [sentence_case(c, board.split() if board else []) for c in chips]
                m = re.search(r"(?im)^\W*circled\W*:\s*(.+)$", look)
                if m: chips = best_first(chips, [m.group(1)])
            rec = {"model": LABEL, "case": case, "version": version, "seconds": round(time.time() - t, 1), "look": look, "answer": answer, "chips": chips}
            out.append(rec)
            print(f"=== {LABEL} | {case} | {version} | {rec['seconds']}s\nLOOK: {look}\nANSWER: {answer!r}\nCHIPS: {chips}\n", flush=True)
print("RAWJSON-BEGIN"); print(json.dumps(out)); print("RAWJSON-END")
