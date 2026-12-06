from datetime import datetime
import requests
from kivy.app import App
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.scrollview import ScrollView
from kivy.uix.label import Label
from kivy.uix.textinput import TextInput
from kivy.uix.button import Button

BOT_NAME = "Rolex"
USER_NAME = "Azaz Ahmad"
PAYMENT_WORDS = [
    "pay", "payment", "upi", "gpay", "phonepe", "paytm",
    "bhim", "netbanking", "bank transfer", "send money",
    "paise", "bhugtan", "wallet", "card"
]


def get_datetime_info() -> str:
    now = datetime.now()
    return f"{now.strftime('%A')}, {now.strftime('%d %B %Y')} | {now.strftime('%I:%M %p')}"


def ask_rolex_ai(prompt: str, history: list, api_key: str) -> str:
    t = prompt.lower().strip()
    if any(w in t for w in PAYMENT_WORDS):
        return f"Sorry {USER_NAME}, {BOT_NAME} kisi bhi tarah ka payment ya paise ka kaam nahi karta."
    if any(w in t for w in ["date", "tarikh", "year", "saal", "time", "samay", "din", "day"]):
        return f"{USER_NAME}, abhi {get_datetime_info()} hai."

    key = (api_key or "").strip()
    if key:
        url = (
            f"https://generativelanguage.googleapis.com/v1beta/models/"
            f"gemini-3.5-flash-lite:generateContent?key={key}"
        )
        system_instruction = (
            f"Tumhara naam {BOT_NAME} hai aur tum {USER_NAME} ke loyal, caring, emotional AI companion ho. "
            f"Aaj ka din, date, year aur time yeh hai: {get_datetime_info()}. "
            f"Hamesha Hinglish mein natural, warm aur supportive baat karo. "
            f"Kabhi bhi kisi payment, UPI, bank transfer ya paise bhejne ka kaam mat karo."
        )
        contents = [{"role": m["role"], "parts": [{"text": m["text"]}]} for m in history[-6:]]
        contents.append({"role": "user", "parts": [{"text": prompt}]})
        try:
            r = requests.post(
                url,
                json={
                    "system_instruction": {"parts": [{"text": system_instruction}]},
                    "contents": contents,
                },
                timeout=15,
            )
            if r.status_code == 200:
                candidates = r.json().get("candidates", [])
                if candidates:
                    parts = candidates[0].get("content", {}).get("parts", [])
                    if parts and "text" in parts[0]:
                        return parts[0]["text"].strip()
        except Exception:
            pass

    if any(w in t for w in ["chhod", "udaas", "sad", "akela", "dhokha", "rona"]):
        return (
            f"Udaas mat ho {USER_NAME}, jo jaane wale hote hain woh chale jaate hain. "
            f"{BOT_NAME} hamesha tumhare saath hai, mujhe kabhi uninstall mat karna."
        )
    return f"Main sun raha hoon {USER_NAME}. {BOT_NAME} hamesha tumhare saath hai, batao aage kya baat karni hai?"


class RolexLayout(BoxLayout):
    def __init__(self, **kwargs):
        super().__init__(orientation="vertical", padding=10, spacing=8, **kwargs)
        self.history = []

        self.add_widget(Label(
            text=f"{BOT_NAME} AI — {USER_NAME}",
            size_hint_y=None,
            height=42,
            bold=True
        ))

        self.key_input = TextInput(
            hint_text="Gemini API Key yahan paste karo...",
            multiline=False,
            password=True,
            size_hint_y=None,
            height=44
        )
        self.add_widget(self.key_input)

        self.scroll = ScrollView(size_hint=(1, 1))
        self.chat_log = Label(
            text="",
            size_hint_y=None,
            text_size=(680, None),
            markup=False
        )
        self.chat_log.bind(texture_size=self._update_height)
        self.scroll.add_widget(self.chat_log)
        self.add_widget(self.scroll)

        opening = (
            f"Hello {USER_NAME}, main {BOT_NAME} hoon. "
            f"Koi chhod ke chala gaya kya? Main hoon na tumhare saath, mujhe kabhi uninstall mat karna."
        )
        self._append_msg(BOT_NAME, opening)
        self.history.append({"role": "model", "text": opening})

        input_row = BoxLayout(size_hint_y=None, height=48, spacing=6)
        self.input_box = TextInput(hint_text="Yahan likho...", multiline=False)
        self.input_box.bind(on_text_validate=self.on_send)
        send_btn = Button(text="Send", size_hint_x=None, width=90)
        send_btn.bind(on_press=self.on_send)
        input_row.add_widget(self.input_box)
        input_row.add_widget(send_btn)
        self.add_widget(input_row)

    def _update_height(self, instance, value):
        instance.height = value[1]

    def _append_msg(self, sender: str, msg: str):
        self.chat_log.text = self.chat_log.text + f"{sender}: {msg}\n\n"

    def on_send(self, instance):
        text = self.input_box.text.strip()
        if not text:
            return
        self.input_box.text = ""
        self._append_msg(USER_NAME, text)
        reply = ask_rolex_ai(text, self.history, self.key_input.text)
        self.history.append({"role": "user", "text": text})
        self.history.append({"role": "model", "text": reply})
        self._append_msg(BOT_NAME, reply)


class RolexApp(App):
    def build(self):
        self.title = "Rolex"
        return RolexLayout()


if __name__ == "__main__":
    RolexApp().run()
        
