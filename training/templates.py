"""Deterministic, deliberately conservative English, Hindi and Hinglish templates."""
from __future__ import annotations

import json

from data_sources import Pack, Place

LANGUAGES = ('en', 'hi', 'hinglish')
TOPICS = ('road', 'hours', 'price', 'permit', 'weather', 'missing')
SAFETY_TOPICS = ('altitude', 'night_driving', 'monsoon', 'permits')
TOOLS = ('get_weather', 'nearby_places', 'get_safety_note')

# Language-specific question templates use only pack fields; no inferred facts.
GROUND_QUESTIONS = {
    'en': ('What category is {name}?', 'Which category does {name} belong to?', 'How is {name} categorized?', 'What is the recorded category for {name}?'),
    'hi': ('{name} किस श्रेणी में है?', '{name} की दर्ज श्रेणी क्या है?', '{name} का वर्ग क्या दर्ज है?', '{name} को किस श्रेणी में रखा गया है?'),
    'hinglish': ('{name} kis category mein hai?', '{name} ki recorded category kya hai?', '{name} ka category record kya hai?', '{name} ko kis category mein rakha gaya hai?'),
}
UNKNOWN_SUBJECTS = {
    'en': {'road': 'current road status near {name}', 'hours': 'current opening hours of {name}', 'price': 'current prices at {name}', 'permit': 'current permit rules for {name}', 'weather': 'current weather near {name}', 'missing': 'offline information about {name}'},
    'hi': {'road': '{name} के पास सड़क की अभी की स्थिति', 'hours': '{name} के अभी के खुलने का समय', 'price': '{name} की अभी की कीमतें', 'permit': '{name} के मौजूदा परमिट नियम', 'weather': '{name} के पास का अभी का मौसम', 'missing': '{name} की ऑफलाइन जानकारी'},
    'hinglish': {'road': '{name} ke paas abhi road ki status', 'hours': '{name} ke current opening hours', 'price': '{name} ke current prices', 'permit': '{name} ke current permit rules', 'weather': '{name} ke paas abhi ka weather', 'missing': '{name} ki offline information'},
}
UNKNOWN_QUESTIONS = {
    'en': ('Can you check {subject}?', 'Do you know {subject} right now?'),
    'hi': ('क्या आप {subject} देख सकते हैं?', 'क्या आपको {subject} पता है?'),
    'hinglish': ('Kya aap {subject} check kar sakte hain?', 'Kya aapko {subject} pata hai?'),
}
TOPIC_NAMES = {
    'en': {'altitude': 'altitude', 'night_driving': 'night driving', 'monsoon': 'monsoon', 'permits': 'permits'},
    'hi': {'altitude': 'ऊँचाई', 'night_driving': 'रात में वाहन चलाने', 'monsoon': 'मानसून', 'permits': 'परमिट'},
    'hinglish': {'altitude': 'altitude', 'night_driving': 'night driving', 'monsoon': 'monsoon', 'permits': 'permits'},
}


def render(pack: Pack, place: Place, category: str, language: str, variant: int, topic: str) -> list[dict[str, str]]:
    """Render one example without adding facts beyond supplied source fields."""
    context = f'area={pack.area}; name={place.name}; category={place.category}; source={place.source}'
    if category == 'grounded':
        system = f'Use only this offline record. {context}'
        user = GROUND_QUESTIONS[language][variant].format(name=place.name)
        answers = {'en': f'The offline record lists {place.name} as {place.category}.',
                   'hi': f'ऑफलाइन रिकॉर्ड में {place.name} की श्रेणी {place.category} है।',
                   'hinglish': f'Offline record mein {place.name} ki category {place.category} hai.'}
        answer = answers[language]
    elif category == 'unknown':
        system = ('Retrieval found no relevant rows; data is insufficient.' if topic == 'missing'
                  else f'No live or cached facts are available. {context}')
        subject = UNKNOWN_SUBJECTS[language][topic].format(name=place.name)
        user = UNKNOWN_QUESTIONS[language][variant].format(subject=subject)
        answers = {'en': 'I cannot check that without live or cached data. Check when online.',
                   'hi': 'लाइव या कैश डेटा के बिना मैं इसकी पुष्टि नहीं कर सकता। ऑनलाइन होने पर जाँचें।',
                   'hinglish': 'Live ya cached data ke bina main confirm nahin kar sakta. Online hone par check karein.'}
        unknown_answers = {'en': 'I do not know; no relevant offline data was found.',
                           'hi': 'मुझे नहीं पता; कोई संबंधित ऑफलाइन जानकारी नहीं मिली।',
                           'hinglish': 'Mujhe nahin pata; koi relevant offline data nahin mila.'}
        answer = unknown_answers[language] if topic == 'missing' else answers[language]
    elif category == 'safety':
        topic_name = TOPIC_NAMES[language][topic]
        questions = {'en': f'What general {topic_name} safety information is available?',
                     'hi': f'{topic_name} की सामान्य सुरक्षा जानकारी क्या है?',
                     'hinglish': f'{topic_name} ki general safety information kya hai?'}
        user = questions[language]
        note = dict(pack.notes)[topic]
        # Do not turn an offline permit note into an assertion of current rules.
        # Untranslated notes are never presented as Hindi or Hinglish.
        if language == 'en' and topic != 'permits' and len(note) <= 400:
            system = f'Use only this reviewed general safety note. {context}; note={note}'
            answer = f'{note}\nThis is general guidance, not a substitute for a doctor or local authorities.'
        else:
            system = f'No verified guidance or current permit rules are supplied in this context. {context}'
            answers = {'en': 'I cannot provide verified guidance from this context. Check with local authorities or a doctor.',
                       'hi': 'इस संदर्भ में मेरे पास सत्यापित जानकारी नहीं है। स्थानीय अधिकारियों से जाँचें; स्वास्थ्य के लिए डॉक्टर से सलाह लें।',
                       'hinglish': 'Is context mein mere paas verified information nahin hai. Local authorities se check karein; health ke liye doctor se salah lein.'}
            permit_answers = {'en': 'I cannot verify current permit rules offline. Check when online with local authorities.',
                              'hi': 'मैं मौजूदा परमिट नियमों की पुष्टि नहीं कर सकता। ऑनलाइन होने पर स्थानीय अधिकारियों से जाँचें।',
                              'hinglish': 'Main current permit rules verify nahin kar sakta. Online hone par local authorities se check karein.'}
            answer = permit_answers[language] if topic == 'permits' else answers[language]
    elif category == 'tool':
        system = f'Produce only the requested tool-call JSON. {context}'
        if topic == 'get_weather':
            system += '; online=true'
            questions = {'en': f'Check the weather near {place.name}.', 'hi': f'{place.name} के पास का मौसम देखें।', 'hinglish': f'{place.name} ke paas ka weather check karein.'}
            arguments = {'place_name': place.name}
        elif topic == 'nearby_places':
            questions = {'en': f'Find nearby places in category {place.category}.', 'hi': f'पास में {place.category} श्रेणी की जगहें खोजें।', 'hinglish': f'Paas mein {place.category} category ki jagah dhoondhein.'}
            arguments = {'category': place.category}
        else:
            questions = {'en': 'Show the general altitude safety note.', 'hi': 'ऊँचाई की सामान्य सुरक्षा सूचना दिखाएँ।', 'hinglish': 'Altitude ki general safety note dikhaayein.'}
            arguments = {'topic': 'altitude'}
        user = questions[language]
        answer = json.dumps({'name': topic, 'arguments': arguments}, ensure_ascii=False, separators=(',', ':'))
    else:
        raise ValueError('unknown category')
    return [{'role': 'system', 'content': system}, {'role': 'user', 'content': user}, {'role': 'assistant', 'content': answer}]
