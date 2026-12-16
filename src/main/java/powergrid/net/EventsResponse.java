package powergrid.net;

import powergrid.model.GridEvent;

import java.util.List;

// События модели, накопленные на сервере; next - номер, с которого клиенту запрашивать следующую порцию
public record EventsResponse(long next, List<GridEvent> events) {
}
