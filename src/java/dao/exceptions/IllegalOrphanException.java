package dao.exceptions;

import java.util.List;

public class IllegalOrphanException extends Exception {
    public IllegalOrphanException(List<String> messages) {
        super((messages != null && messages.size() > 0 ? messages.get(0) : null));
    }
}
