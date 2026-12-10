package com.fluxora.dto.response;

import com.fluxora.entity.Category;

public record CategoryResponse(
        Long id,
        String name
) {
    public static CategoryResponse from(Category category){
        return new CategoryResponse(
                category.getId(),
                category.getName()
        );
    }
}
