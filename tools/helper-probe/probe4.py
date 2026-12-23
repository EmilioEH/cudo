"""Round 4: the app's exact name questions (HelperPrompts.namesLook / namesAsk / namesRetry) and its reader, 3 refreshes per frame."""
import json, os, re, sys, time
import litert_lm
MODEL = sys.argv[1]; HERE = os.path.dirname(os.path.abspath(__file__))
def numbered(lines): return "\n".join(f"{i+1}. {t}" for i, t in enumerate(lines))
def names_look(close_ups, holds, marks):
    intro = ("These pictures come from one frame on a whiteboard app: first the whole frame, then each picture in it up close." if close_ups > 0
             else "This is one frame from a whiteboard app.")
    holding = f" The frame holds {holds}." if holds else ""
    ask = ("Hand-drawn circles and arrows usually point at the thing the owner cares about. First answer in one sentence: what do the pictures show, and what exactly is inside the hand-drawn circles (a button, a word, an icon, a part of a screen)?"
           if marks else "First answer in one sentence: what does the frame show? Read any words and say what the pictures in it show.")
    return f"{intro}{holding}\n{ask}"
def names_ask(texts, holds, current, avoid, alone):
    s = ""
    if alone: s += "You name frames on a whiteboard.\n"
    if texts: s += "Text in the frame:\n" + numbered(texts) + "\n"
    if alone and holds: s += f"The frame holds {holds}.\n"
    if current and not re.fullmatch(r"Frame( \d+)?", current): s += f'Its name now is "{current}".\n'
    s += "Write 3 different names for this frame, each 2 to 4 words, in sentence case, saying what the frame is about, the way someone would name a folder. "
    s += "Never use vague words like collection, space, memories, visual, creative, ideas or board.\n"
    if avoid: s += "Don't repeat these names: " + ", ".join(avoid) + ".\n"
    s += "Reply with exactly 3 lines, one name per line, and nothing else."
    return s
def names_retry(about, texts, avoid):
    s = "Name a frame on a whiteboard in 2 to 4 words.\n"
    if about: s += "The frame shows: " + about.replace("\n", " ")[:300] + "\n"
    if texts: s += "Text in the frame:\n" + numbered(texts) + "\n"
    if avoid: s += "Don't repeat these names: " + ", ".join(avoid) + ".\n"
    s += "Write 3 names, one per line. Write only the names: no numbers, no quotes, no code, no other words."
    return s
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
        k = text.find('"names"'); part = text[k+7:] if k >= 0 else (text.lstrip() if text.lstrip().startswith("[") else None)
        if part is not None: raw = re.findall(r'"([^"\n]{2,60})"', part)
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
STICKIES = ["Faster checkout", "Dark mode", "Offline maps", "Price too high", "Onboarding is long", "Widgets", "Share to friends", "Login fails", "Cheaper plan"]
# (case, pictures, words, holds, marks)
CASES = [
    ("Frame 5", ["frame5_big.jpg", "f5_left.jpg", "f5_right.jpg"], [], "2 pictures and 2 hand-drawn marks", True),
    ("Collage photo", ["photos.jpg"], [], "a picture", False),
    ("Stickies (words only)", [], STICKIES, "", False),
    ("Stickies with a drawing", ["stickies.jpg"], STICKIES, "a hand-drawn mark", True),
    ("Phone mockup (words)", [], ["Profile", "Name", "Place", "Bio goes here"], "2 shapes", False),
]
def text_of(resp):
    return "".join(c.get("text", "") for c in resp.get("content", []) if isinstance(c, dict)) if isinstance(resp, dict) else str(resp)
out = []
with litert_lm.Engine(MODEL, backend=litert_lm.Backend.CPU(), vision_backend=litert_lm.Backend.CPU(), max_num_images=4) as engine:
    for case, pics, words, holds, marks in CASES:
        offered = []
        for r in range(3):
            t = time.time(); avoid = offered[-9:]; about = ""; answer = ""; retry = None
            with engine.create_conversation() as conv:
                if pics:
                    about = text_of(conv.send_message(litert_lm.Contents.of(*[litert_lm.Content.ImageFile(os.path.join(HERE, p)) for p in pics], names_look(len(pics) - 1, holds, marks))))
                    answer = text_of(conv.send_message(names_ask(words, holds, "Frame 5", avoid, False)))
                else:
                    answer = text_of(conv.send_message(names_ask(words, holds, "Frame 5", avoid, True)))
            chips = parse(answer)
            if len(chips) < 2:
                with engine.create_conversation() as conv:
                    retry = text_of(conv.send_message(names_retry(about, words, avoid)))
                chips = (chips + [c for c in parse(retry) if c.lower() not in [x.lower() for x in chips]])[:3]
            offered += chips
            rec = {"case": case, "tap": r, "seconds": round(time.time() - t, 1), "about": about, "answer": answer, "retry": retry, "chips": chips}
            out.append(rec)
            print(f"=== {case} | {'first' if r == 0 else 'refresh ' + str(r)} | {rec['seconds']}s\nABOUT: {about}\nANSWER: {answer!r}\nRETRY: {retry!r}\nCHIPS: {chips}\n", flush=True)
print("RAWJSON-BEGIN"); print(json.dumps(out)); print("RAWJSON-END")
