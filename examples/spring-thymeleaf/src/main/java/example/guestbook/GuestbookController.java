package example.guestbook;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class GuestbookController {

    /** How an entry is shown. Each constant names complete Tailwind classes, so the scanner finds them. */
    public enum Mood {
        HAPPY("border-emerald-300 bg-emerald-50"),
        CURIOUS("border-sky-300 bg-sky-50"),
        GRUMPY("border-rose-300 bg-rose-50");

        private final String css;

        Mood(String css) {
            this.css = css;
        }

        public String getCss() {
            return css;
        }
    }

    public record Entry(String name, String message, Mood mood) {
    }

    private final List<Entry> entries = new CopyOnWriteArrayList<>(List.of(
            new Entry("Ada", "No Node.js was installed to style this page.", Mood.HAPPY)));

    @GetMapping("/")
    String page(Model model) {
        model.addAttribute("entries", entries);
        model.addAttribute("moods", Mood.values());
        return "guestbook";
    }

    @PostMapping("/entries")
    String sign(@RequestParam String name, @RequestParam String message, @RequestParam Mood mood) {
        if (!name.isBlank() && !message.isBlank()) {
            entries.add(new Entry(name.strip(), message.strip(), mood));
        }
        return "redirect:/";
    }
}
