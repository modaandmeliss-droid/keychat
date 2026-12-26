package dev.keychat.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object Lang {
    val all = listOf("uk" to "Українська", "ru" to "Русский", "en" to "English")
    var code by mutableStateOf("uk")
        private set

    fun init(context: Context) {
        val system = java.util.Locale.getDefault().language
        val saved = context.getSharedPreferences("lang", Context.MODE_PRIVATE).getString("code", null)
        code = saved ?: if (system == "uk" || system == "ru") system else "en"
    }

    fun set(context: Context, value: String) {
        context.getSharedPreferences("lang", Context.MODE_PRIVATE).edit().putString("code", value).apply()
        code = value
    }
}

private val words = mapOf(
    "API-ключ" to ("API-ключ" to "API key"),
    "OpenAI, OpenRouter, DeepSeek, Groq, Mistral та інші" to ("OpenAI, OpenRouter, DeepSeek, Groq, Mistral и другие" to "OpenAI, OpenRouter, DeepSeek, Groq, Mistral and more"),
    "Видалити чат?" to ("Удалить чат?" to "Delete chat?"),
    "Видалити" to ("Удалить" to "Delete"),
    "Головна" to ("Главная" to "Home"),
    "Додайте API-ключ у налаштуваннях" to ("Добавьте API-ключ в настройках" to "Add an API key in settings"),
    "Додати файл" to ("Добавить файл" to "Attach file"),
    "Закрити" to ("Закрыть" to "Close"),
    "Зберегти" to ("Сохранить" to "Save"),
    "Збережено" to ("Сохранено" to "Saved"),
    "Ключ із Google AI Studio" to ("Ключ из Google AI Studio" to "Key from Google AI Studio"),
    "Копіювати" to ("Копировать" to "Copy"),
    "Модель" to ("Модель" to "Model"),
    "Моделі" to ("Модели" to "Models"),
    "Надіслати" to ("Отправить" to "Send"),
    "Назад" to ("Назад" to "Back"),
    "Налаштування" to ("Настройки" to "Settings"),
    "Напишіть повідомлення" to ("Напишите сообщение" to "Write a message"),
    "Не вдалося завантажити список" to ("Не удалось загрузить список" to "Could not load the list"),
    "Не вдалося зберегти налаштування" to ("Не удалось сохранить настройки" to "Could not save settings"),
    "Не вдалося зберегти" to ("Не удалось сохранить" to "Could not save"),
    "Новий чат" to ("Новый чат" to "New chat"),
    "Обирай, спілкуйся, досліджуй" to ("Выбирай, общайся, исследуй" to "Choose, chat, explore"),
    "Один додаток — всі ШІ моделі" to ("Одно приложение — все ИИ-модели" to "One app — all AI models"),
    "Перегляд" to ("Просмотр" to "Preview"),
    "Код" to ("Код" to "Code"),
    "Розгорнути" to ("Развернуть" to "Expand"),
    "Повідомлення" to ("Сообщение" to "Message"),
    "Показати" to ("Показать" to "Show"),
    "Популярні моделі" to ("Популярные модели" to "Popular models"),
    "Пошук, посилання та запуск коду" to ("Поиск, ссылки и запуск кода" to "Search, links and code execution"),
    "Пошук моделей..." to ("Поиск моделей..." to "Search models..."),
    "Пошук" to ("Поиск" to "Search"),
    "Провайдер повернув порожній список" to ("Провайдер вернул пустой список" to "The provider returned an empty list"),
    "Профіль" to ("Профиль" to "Profile"),
    "Системний промпт" to ("Системный промпт" to "System prompt"),
    "Скасувати" to ("Отмена" to "Cancel"),
    "Список" to ("Список" to "List"),
    "Сховати" to ("Скрыть" to "Hide"),
    "Чати" to ("Чаты" to "Chats"),
    "Не вдалося відкрити" to ("Не удалось открыть" to "Could not open"),
    "понад 8 МБ" to ("больше 8 МБ" to "over 8 MB"),
    "цей формат не підтримується" to ("этот формат не поддерживается" to "unsupported format"),
    "забагато тексту" to ("слишком много текста" to "too much text"),
)

fun tr(uk: String): String = when (Lang.code) {
    "ru" -> words[uk]?.first
    "en" -> words[uk]?.second
    else -> null
} ?: uk
