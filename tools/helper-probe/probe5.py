"""Round 5: photo names, as the app asks them (HelperPrompts.photoLook, namesAsk and namesRetry for a picture), and its reader; first name = auto-name, then a refresh."""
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
def photo_look():
    return ("This is one picture on a whiteboard app. It may be a photo, a screenshot or a drawing.\n"
            "First answer in one sentence: what does the picture show? Read any words in it, and if it's a screenshot, say which app or screen it is.")
def names_ask(texts, holds, current, avoid, alone, thing="frame"):
    s = ""
    if alone: s += f"You name {thing}s on a whiteboard.\n"
    if texts: s += f"Text in the {thing}:\n" + numbered(texts) + "\n"
    if alone and holds: s += f"The {thing} holds {holds}.\n"
    if current and not re.fullmatch(r"(Frame|Photo)( \d+)?", current): s += f'Its name now is "{current}".\n'
    s += f"Write 3 different names for this {thing}, each 2 to 4 words, in sentence case, saying what the {thing} {'is about' if thing == 'frame' else 'shows'}, the way someone would name a folder. "
    s += "Never use vague words like collection, space, memories, visual, creative, ideas or board.\n"
    if avoid: s += "Don't repeat these names: " + ", ".join(avoid) + ".\n"
    s += "Reply with exactly 3 lines, one name per line, and nothing else."
    return s
def names_retry(about, texts, avoid, thing="frame"):
    s = f"Name a {thing} on a whiteboard in 2 to 4 words.\n"
    if about: s += f"The {thing} shows: " + about.replace("\n", " ")[:300] + "\n"
    if texts: s += f"Text in the {thing}:\n" + numbered(texts) + "\n"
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
PICS = ["f5_left.jpg", "f5_right.jpg", "photos.jpg", "dog.jpg", "valley.jpg", "desk.jpg", "city.jpg", "textframe.jpg"]
def quoted(about):
    """Words the model read in the picture: quoted phrases of 4 words or more."""
    return [q.strip().rstrip(".") for q in re.findall(r'["\u201c]([^"\u201d\n]{8,120})["\u201d]', about) if len(q.split()) >= 4][:3]
def text_of(resp):
    return "".join(c.get("text", "") for c in resp.get("content", []) if isinstance(c, dict)) if isinstance(resp, dict) else str(resp)
out = []
with litert_lm.Engine(MODEL, backend=litert_lm.Backend.CPU(), vision_backend=litert_lm.Backend.CPU(), max_num_images=4) as engine:
    for pic in PICS:
        path = os.path.join(HERE, pic)
        if not os.path.isfile(path): print("MISSING", pic); continue
        offered = []
        for r in range(2):
            t = time.time(); avoid = offered[-9:]; retry = None
            with engine.create_conversation() as conv:
                about = text_of(conv.send_message(litert_lm.Contents.of(litert_lm.Content.ImageFile(path), photo_look())))
                words = quoted(about)
                answer = text_of(conv.send_message(names_ask(words, "", "", avoid, False, thing="picture")))
            chips = parse(answer)
            if len(chips) < 2:
                with engine.create_conversation() as conv:
                    retry = text_of(conv.send_message(names_retry(about, quoted(about), avoid, thing="picture")))
                chips = (chips + [c for c in parse(retry) if c.lower() not in [x.lower() for x in chips]])[:3]
            offered += chips
            rec = {"pic": pic, "tap": r, "seconds": round(time.time() - t, 1), "about": about, "answer": answer, "retry": retry, "chips": chips}
            out.append(rec)
            print(f"=== {pic} | {'auto-name' if r == 0 else 'refresh'} | {rec['seconds']}s\nABOUT: {about}\nANSWER: {answer!r}\nRETRY: {retry!r}\nCHIPS: {chips}\nAUTO NAME: {chips[0] if chips else None}\n", flush=True)
print("RAWJSON-BEGIN"); print(json.dumps(out)); print("RAWJSON-END")
