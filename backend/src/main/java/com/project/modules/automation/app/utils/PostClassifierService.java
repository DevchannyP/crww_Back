package com.project.modules.automation.app.utils;

import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class PostClassifierService {

    private final Map<String, List<String>> categoryKeywords;

    public PostClassifierService() {
        categoryKeywords = new LinkedHashMap<>();
        categoryKeywords.put("Comedy", Arrays.asList(
            "comedy", "stand-up", "joke", "funny", "meme", "humor", "laugh", "prank"
        ));
        categoryKeywords.put("Gaming", Arrays.asList(
            "game", "gamer", "playstation", "xbox", "nintendo", "fortnite", "minecraft", "league of legends", "valorant", "pubg"
        ));
        categoryKeywords.put("Animals", Arrays.asList(
            "dog", "cat", "puppy", "kitten", "animal", "pet", "cute", "wildlife"
        ));
        categoryKeywords.put("Sports", Arrays.asList(
            "soccer", "football", "nba", "mlb", "nfl", "basketball", "baseball", "olympics"
        ));
        categoryKeywords.put("News", Arrays.asList(
            "news", "breaking", "headline", "report", "journalist", "politics"
        ));
    }

    public String classifyPost(String title) {
        if (title == null || title.isBlank()) return "Others";
        String lowerTitle = title.toLowerCase();
        
        for (Map.Entry<String, List<String>> entry : categoryKeywords.entrySet()) {
            String category = entry.getKey();
            for (String keyword : entry.getValue()) {
                if (lowerTitle.contains(keyword.toLowerCase())) {
                    return category;
                }
            }
        }
        return "Others";
    }

    public Map<String, List<Map<String, String>>> classifyPosts(List<Map<String, String>> posts) {
        Map<String, List<Map<String, String>>> groupedPosts = new HashMap<>();
        
        for (Map<String, String> post : posts) {
            String title = post.getOrDefault("title", "");
            String category = classifyPost(title);
            
            groupedPosts.putIfAbsent(category, new ArrayList<>());
            groupedPosts.get(category).add(post);
        }
        
        return groupedPosts;
    }
}