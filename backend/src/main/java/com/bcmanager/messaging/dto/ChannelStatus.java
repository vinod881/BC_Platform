package com.bcmanager.messaging.dto;

import com.bcmanager.messaging.Channel;
import java.util.List;

/** Whether a channel will really send. Never contains a credential. */
public record ChannelStatus(Channel channel, boolean enabled, String provider, boolean configured, String hint,
                            List<String> providers) {
}
