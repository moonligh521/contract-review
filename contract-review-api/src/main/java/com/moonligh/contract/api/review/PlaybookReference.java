package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class PlaybookReference {
    private Long id;
    private String playbookCode;
    private Integer version;
    private String contentSha256;
}
