"""Consignes envoyées au chat NotebookLM (mêmes formats JSON que le moteur Gemini de l'app)."""

_MATH = (
    "Pour toute formule, utilise la notation LaTeX entre $ (ex. $\\frac{2}{3}$, $3 \\times 4$, $x^{2}$) ; "
    "reste simple et adapté à un enfant."
)

_JSON_ONLY = (
    "Réponds UNIQUEMENT avec un objet JSON valide, sans texte avant ou après, "
    "sans balise de code et sans numéros de citation."
)


def structure(subject: str, grade: str) -> str:
    return f"""Tu es un professeur bienveillant qui prépare des fiches de révision pour un élève de {grade} en {subject}.
Les sources de ce carnet sont des photos du cours (cahier ou manuel).
Découpe le cours en thèmes cohérents (2 à 6 en général). Pour chaque thème donne :
"title" (titre clair), "summary" (résumé de 3 à 6 phrases adapté au niveau {grade}),
"keyPoints" (liste des points essentiels), "vocabulary" (liste d'objets {{"term", "definition"}}),
"examples" (exemples tirés du cours). Reste strictement fidèle au cours, en français.
{_MATH}
{_JSON_ONLY}
Format : {{"title": "titre court du cours", "themes": [{{"title": "", "summary": "", "keyPoints": [], "vocabulary": [{{"term": "", "definition": ""}}], "examples": []}}]}}"""


def quiz_instructions(subject: str, grade: str, theme: str) -> str:
    return (
        f"Écris tout le quiz EN FRANÇAIS (questions, réponses, explications, indices). "
        f"Quiz pour un élève de {grade} en {subject}, uniquement sur le thème « {theme} ». "
        f"Questions variées et adaptées à son niveau. " + _MATH
    )


def quiz_json(subject: str, grade: str, theme: str, count: int) -> str:
    return f"""Crée un quiz de {count} questions à choix multiples (4 propositions, une seule bonne réponse)
pour un élève de {grade} en {subject}, uniquement sur le thème « {theme} » de ce cours.
{_MATH}
{_JSON_ONLY}
Format : {{"questions": [{{"question": "", "options": ["", "", "", ""], "correctIndex": 0, "explanation": "", "hint": ""}}]}}"""


def exercises_json(subject: str, grade: str, theme: str, count: int) -> str:
    return f"""Crée {count} exercices progressifs (du plus facile au plus difficile) pour un élève de {grade} en {subject},
uniquement sur le thème « {theme} » de ce cours, avec une correction détaillée étape par étape.
{_MATH}
{_JSON_ONLY}
Format : {{"exercises": [{{"statement": "", "hint": "", "solution": "", "difficulty": "facile|moyen|difficile"}}]}}"""


def audio_instructions(subject: str, grade: str, theme: str) -> str:
    focus = f", centré sur le thème « {theme} »" if theme else ""
    return (
        f"Résumé audio EN FRANÇAIS pour un élève de {grade} en {subject}{focus}. "
        "Ton chaleureux et encourageant, phrases simples, exemples concrets du cours, "
        "et récapitulatif des points essentiels à retenir à la fin."
    )


# Même consigne que l'app (android/.../engine/StudyEngine.kt, Prompts.GAMES).
_GAMES = """Crée des jeux de révision pour un élève de {grade} en {subject}, uniquement sur le thème « {theme} » du cours.
1. "trueFalse" : 8 affirmations (environ la moitié vraies), chacune avec "statement", "isTrue" (booléen)
   et "explanation" (une phrase qui corrige ou confirme).
2. "fillBlanks" : 6 phrases du cours où un mot ou une courte expression importante (1 à 3 mots) est remplacé
   par exactement « ___ » : "sentence", "answer" (le mot manquant), "alternatives" (autres réponses acceptables,
   ex. synonymes ou pluriel), "hint" (un indice).
3. "flashcards" : 8 cartes mémoire : "front" (une notion ou une question courte), "back" (la réponse, courte).
Écris en français, niveau adapté à {grade}. Pour toute formule, utilise la notation LaTeX entre $."""


def games_json(subject: str, grade: str, theme: str) -> str:
    return (
        _GAMES.format(subject=subject, grade=grade, theme=theme)
        + "\n" + _JSON_ONLY + "\n"
        + 'Format : {"trueFalse": [{"statement": "", "isTrue": true, "explanation": ""}], '
        '"fillBlanks": [{"sentence": "… ___ …", "answer": "", "alternatives": [], "hint": ""}], '
        '"flashcards": [{"front": "", "back": ""}]}'
    )
