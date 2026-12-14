package com.moonligh.contract.api.revision;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.Drafter;
import com.moonligh.contract.api.enums.RevisionAction;
import com.moonligh.contract.api.enums.RevisionFlag;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class RevisionItem {
    private Long revisionId;
    private Long findingId;
    private RevisionAction action;
    private RevisionTargetDto target;
    private String newText;
    private String alternateText;
    private Drafter drafter;
    private List<RevisionFlag> flags = new ArrayList<>();
}
