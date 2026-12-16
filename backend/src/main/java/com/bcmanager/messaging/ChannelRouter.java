package com.bcmanager.messaging;

import com.bcmanager.settings.SettingService;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/** Finds the sender for a channel. The WhatsApp provider is read from the settings on every call. */
@Component
public class ChannelRouter {

    private final Map<Channel, Map<String, ChannelSender>> senders = new EnumMap<>(Channel.class);
    private final SettingService settings;

    public ChannelRouter(List<ChannelSender> all, SettingService settings) {
        this.settings = settings;
        for (ChannelSender s : all) {
            senders.computeIfAbsent(s.channel(), c -> new TreeMap<>()).put(s.providerId(), s);
        }
    }

    public Optional<ChannelSender> find(Channel channel) {
        Map<String, ChannelSender> byId = senders.getOrDefault(channel, Map.of());
        if (channel == Channel.WHATSAPP) {
            return Optional.ofNullable(byId.get(settings.getString(SettingService.WHATSAPP_PROVIDER)));
        }
        return byId.values().stream().findFirst();
    }

    public List<String> providerIds(Channel channel) {
        return List.copyOf(senders.getOrDefault(channel, Map.of()).keySet());
    }
}
