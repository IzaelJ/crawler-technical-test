package com.crawler.adapters.web;

import com.crawler.adapters.dto.CrawlView;
import com.crawler.adapters.web.mappers.CrawlDtoMapper;
import com.crawler.application.usecase.GetCrawl;
import com.crawler.application.usecase.StartCrawl;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.infrastructure.cache.CrawlViewCache;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;

import static spark.Spark.*;

public class CrawlController {

    private static final Logger logger = LoggerFactory.getLogger(CrawlController.class);
    private static final int MIN_KEYWORD_LENGTH = 4;
    private static final int MAX_KEYWORD_LENGTH = 32;
    private static final String CONTENT_TYPE_JSON = "application/json";

    private final Gson gson;
    private final StartCrawl startCrawl;
    private final GetCrawl getCrawl;
    private final CrawlViewCache viewCache;

    public CrawlController(StartCrawl startCrawl, GetCrawl getCrawl, CrawlViewCache viewCache, Gson gson) {
        this.startCrawl = startCrawl;
        this.getCrawl = getCrawl;
        this.viewCache = viewCache;
        this.gson = gson;
    }

    public void registerRoutes() {
        post("/crawl", (req, res) -> {
            res.type(CONTENT_TYPE_JSON);

            try {
                String contentType = req.contentType();
                if (contentType == null || !contentType.contains(CONTENT_TYPE_JSON)) {
                    res.status(415);
                    return errorResponse("Content-Type must be application/json");
                }

                KeywordRequest request = gson.fromJson(req.body(), KeywordRequest.class);
                String keyword = request != null ? request.keyword : null;

                if (!isValidKeyword(keyword)) {
                    res.status(400);
                    return errorResponse(String.format("Invalid keyword length (%d–%d)", MIN_KEYWORD_LENGTH, MAX_KEYWORD_LENGTH));
                }

                String id = startCrawl.execute(keyword);
                res.status(201);
                return successResponse(id);

            } catch (JsonSyntaxException e) {
                logger.warn("Invalid JSON in request body", e);
                res.status(400);
                return errorResponse("Invalid JSON format");
            } catch (IllegalArgumentException e) {
                logger.warn("Invalid argument: {}", e.getMessage());
                res.status(400);
                return errorResponse(e.getMessage());
            } catch (Exception e) {
                logger.error("Error processing crawl request", e);
                res.status(500);
                return errorResponse("Internal server error");
            }
        });

        get("/crawl/:id", (req, res) -> {
            res.type(CONTENT_TYPE_JSON);

            try {
                String id = req.params(":id");
                logger.debug("Fetching crawl status for id: {}", id);

                CrawlView view = viewCache.get(id);

                if (view == null) {
                    Optional<CrawlRecord> recordOpt = getCrawl.execute(id);
                    if (recordOpt.isEmpty()) {
                        logger.warn("Crawl not found: {}", id);
                        res.status(404);
                        return errorResponse("Crawl not found");
                    }
                    view = CrawlDtoMapper.toView(recordOpt.get(), 200);
                }

                res.status(200);
                return gson.toJson(view);

            } catch (Exception e) {
                logger.error("Error fetching crawl status", e);
                res.status(500);
                return errorResponse("Internal server error");
            }
        });
    }

    private boolean isValidKeyword(String keyword) {
        return keyword != null && keyword.length() >= MIN_KEYWORD_LENGTH && keyword.length() <= MAX_KEYWORD_LENGTH;
    }

    private String errorResponse(String message) {
        return gson.toJson(Map.of("error", message));
    }

    private String successResponse(String id) {
        return gson.toJson(Map.of("id", id));
    }

    private static class KeywordRequest {
        String keyword;
    }
}