package com.reverde.resource.controller;

import com.reverde.resource.dto.CategoryDtos.CategoryRequest;
import com.reverde.resource.dto.CategoryDtos.CategoryResponse;
import com.reverde.resource.export.PdfReport;
import com.reverde.resource.export.ResourceExportService;
import com.reverde.resource.service.ResourceCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/resource-categories")
@Tag(name = "Resource categories", description = "Categories used to classify equipment")
public class ResourceCategoryController {

    private final ResourceCategoryService service;
    private final ResourceExportService export;

    public ResourceCategoryController(ResourceCategoryService service, ResourceExportService export) {
        this.service = service;
        this.export = export;
    }

    @GetMapping
    @Operation(summary = "List the categories with their equipment count", description = "Optional search and sort")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid sort value")
    public List<CategoryResponse> findAll(
            @Parameter(description = "Text contained in the name or description") @RequestParam(required = false) String search,
            @Parameter(description = "name, equipmentCount or createdAt, then ,asc or ,desc", example = "equipmentCount,desc")
            @RequestParam(required = false) String sort) {
        return service.findAll(search, sort);
    }

    @GetMapping(value = "/export", produces = "application/pdf")
    @Operation(summary = "Download the categories as a PDF", description = "Same search and sort as the list")
    @ApiResponse(responseCode = "200", description = "PDF file", content = @Content(mediaType = "application/pdf",
            schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "Invalid filter or sort value")
    public ResponseEntity<byte[]> export(
            @Parameter(description = "Text contained in the name or description") @RequestParam(required = false) String search,
            @Parameter(description = "name, equipmentCount or createdAt, then ,asc or ,desc", example = "equipmentCount,desc")
            @RequestParam(required = false) String sort) {
        return PdfReport.download("categories.pdf", export.categories(search, sort));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one category")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Category not found")
    public CategoryResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Create a category", description = "409 if the name already exists")
    @ApiResponse(responseCode = "201", description = "Created: the Location header gives its address", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "409", description = "The name already exists")
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        CategoryResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a category")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "404", description = "Category not found")
    @ApiResponse(responseCode = "409", description = "The name already exists")
    public CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an empty category", description = "409 if equipment still uses it")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Category not found")
    @ApiResponse(responseCode = "409", description = "Equipment still uses this category")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
