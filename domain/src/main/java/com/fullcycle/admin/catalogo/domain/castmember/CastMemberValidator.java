package com.fullcycle.admin.catalogo.domain.castmember;

import com.fullcycle.admin.catalogo.domain.validation.Error;
import com.fullcycle.admin.catalogo.domain.validation.ValidationHandler;
import com.fullcycle.admin.catalogo.domain.validation.Validator;

public class CastMemberValidator extends Validator {

    public static final int NAME_MIN_LENGTH = 3;
    public static final int NAME_MAX_LENGTH = 255;

    private final String name;
    private final CastMemberType type;

    protected CastMemberValidator(final CastMember aMember, final ValidationHandler aHandler) {
        this(aMember.getName(), aMember.getType(), aHandler);
    }

    protected CastMemberValidator(
            final String aName,
            final CastMemberType aType,
            final ValidationHandler aHandler
    ) {
        super(aHandler);
        this.name = aName;
        this.type = aType;
    }

    @Override
    public void validate() {
        checkNameConstraints();
        checkTypeConstraints();
    }

    private void checkNameConstraints() {
        if (this.name == null) {
            this.validationHandler().append(new Error("'name' should not be null"));
            return;
        }

        if (this.name.isBlank()) {
            this.validationHandler().append(new Error("'name' should not be empty"));
            return;
        }

        final int trimmedLength = this.name.trim().length();
        if (trimmedLength < NAME_MIN_LENGTH || this.name.length() > NAME_MAX_LENGTH) {
            this.validationHandler().append(new Error("'name' must be between 3 and 255 characters"));
        }
    }

    private void checkTypeConstraints() {
        if (this.type == null) {
            this.validationHandler().append(new Error("'type' should not be null"));
        }
    }
}
