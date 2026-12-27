package com.studenttimemanage.common.web;

import com.studenttimemanage.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ApiResponseTest {

    @Test
    void okUsesSuccessCode() {
        ApiResponse<String> resp = ApiResponse.ok("hello");
        assertEquals(ErrorCode.OK.code(), resp.code());
        assertEquals("hello", resp.data());
        assertNotNull(resp.message());
    }

    @Test
    void failCarriesErrorCode() {
        ApiResponse<Void> resp = ApiResponse.fail(ErrorCode.POINTS_NOT_ENOUGH, "积分不足");
        assertEquals(ErrorCode.POINTS_NOT_ENOUGH.code(), resp.code());
        assertEquals("积分不足", resp.message());
    }
}
