package com.example.thriftingShop.controller;

import com.example.thriftingShop.entity.Item;
import com.example.thriftingShop.entity.ItemForm;
import com.example.thriftingShop.repository.ItemRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Optional;
import java.util.UUID;

@Controller
public class ItemController {

    private final ItemRepository repo;
    private final Path uploadRoot;

    public ItemController(ItemRepository repo, @Value("${app.upload.dir}") String uploadDir) throws IOException {
        this.repo = repo;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadRoot);
    }

    @GetMapping("/")
    public String list(Model model) {
        model.addAttribute("items", repo.findAll(Sort.by(Sort.Direction.DESC, "id")));
        return "index";
    }

    @GetMapping("/items/new")
    public String newForm(Model model) {
        model.addAttribute("form", new ItemForm());
        return "item-form";
    }

    @PostMapping("/items")
    public String create(@Valid @ModelAttribute("form") ItemForm form,
                         BindingResult binding,
                         RedirectAttributes ra) throws IOException {

        if (binding.hasErrors()) return "item-form";

        MultipartFile file = form.getImage();
        if (file == null || file.isEmpty()) {
            binding.rejectValue("image", "empty", "Please choose an image");
            return "item-form";
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            binding.rejectValue("image", "type", "File must be an image");
            return "item-form";
        }

        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        if (original.contains("..")) {
            binding.rejectValue("image", "path", "Invalid file name");
            return "item-form";
        }

        String ext = StringUtils.getFilenameExtension(original);
        String filename = UUID.randomUUID() + (ext != null ? "." + ext.toLowerCase() : "");
        Path target = uploadRoot.resolve(filename);

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }

        Item item = new Item();
        item.setName(form.getName());
        item.setDescription(form.getDescription());
        item.setPrice(form.getPrice());
        item.setImageFilename(filename);
        repo.save(item);

        ra.addFlashAttribute("message", "Item added!");
        return "redirect:/";
    }

    @PostMapping("/items/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        Optional<Item> opt = repo.findById(id);
        if (opt.isPresent()) {
            Item item = opt.get();
            if (item.getImageFilename() != null) {
                try {
                    Files.deleteIfExists(uploadRoot.resolve(item.getImageFilename()));
                } catch (IOException ignored) {}
            }
            repo.deleteById(id);
            ra.addFlashAttribute("message", "Item deleted.");
        } else {
            ra.addFlashAttribute("message", "Item not found.");
        }
        return "redirect:/";
    }
    @GetMapping("/items/{id:\\d+}")
    public String details(@PathVariable Long id, Model model, RedirectAttributes ra) {
        return repo.findById(id)
                .map(item -> {
                    model.addAttribute("item", item);
                    return "item-details";
                })
                .orElseGet(() -> {
                    ra.addFlashAttribute("message", "Item not found.");
                    return "redirect:/";
                });
    }
}