import { useState, useEffect, useRef } from 'react';
import { Text, Group, ScrollArea, TextInput, Button, Avatar, UnstyledButton, Stack, Badge, ActionIcon, Modal, Tabs, Box, MultiSelect } from '@mantine/core';
import { useAuthStore } from '../store/authStore';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { IconSend, IconUserPlus, IconCheck, IconX, IconLogout, IconUsersGroup, IconPlus, IconUserCircle } from '@tabler/icons-react';

interface User {
  id: number;
  username: string;
  nickname: string;
  avatarUrl?: string;
}

interface ChatGroup {
  id: number;
  ownerId: number;
  name: string;
  description: string;
}

interface FriendRequest {
  id: number;
  senderId: number;
  senderUsername: string;
  senderNickname: string;
  createdAt: string;
}

interface Message {
  senderId: number;
  receiverId?: number; // For private
  groupId?: number;    // For group
  scope: 'PRIVATE' | 'GROUP';
  content: string;
  timestamp: number;
  senderName?: string; // Optional for display in group
}

export function Chat() {
  const { user, logout } = useAuthStore();
  const navigate = useNavigate();
  
  const [activeTab, setActiveTab] = useState<string | null>('friends');
  
  const [friends, setFriends] = useState<User[]>([]);
  const [groups, setGroups] = useState<ChatGroup[]>([]);
  const [requests, setRequests] = useState<FriendRequest[]>([]);
  
  const [selectedChat, setSelectedChat] = useState<{ type: 'PRIVATE' | 'GROUP', id: number, name: string, avatarUrl?: string } | null>(null);
  const [messages, setMessages] = useState<Record<string, Message[]>>({}); // Key format: "PRIVATE_id" or "GROUP_id"
  
  const [inputValue, setInputValue] = useState('');
  const [socket, setSocket] = useState<WebSocket | null>(null);
  
  const [addFriendOpen, setAddFriendOpen] = useState(false);
  const [createGroupOpen, setCreateGroupOpen] = useState(false);
  
  const [searchId, setSearchId] = useState('');
  const [searchResult, setSearchResult] = useState<User | null>(null);
  
  const [newGroupName, setNewGroupName] = useState('');
  const [newGroupDesc, setNewGroupDesc] = useState('');
  const [selectedGroupMembers, setSelectedGroupMembers] = useState<string[]>([]);

  const scrollViewport = useRef<HTMLDivElement>(null);
  // Ref to hold the current active socket to avoid double connections in Strict Mode
  const wsRef = useRef<WebSocket | null>(null);

  useEffect(() => {
    fetchFriends();
    fetchGroups();
    fetchRequests();
    
    // Connect WebSocket
    const ws = connectWebSocket();

    return () => {
      // Cleanup function
      if (ws) {
          console.log("Closing WebSocket connection");
          ws.close();
      }
      if (wsRef.current) {
          wsRef.current.close();
          wsRef.current = null;
      }
    };
  }, []);

  useEffect(() => {
    if (selectedChat) {
        fetchChatHistory(selectedChat);
    }
  }, [selectedChat]);

  const fetchChatHistory = async (chat: { type: 'PRIVATE' | 'GROUP', id: number }) => {
      try {
          const res = await axios.get(`/api/message/history?type=${chat.type}&targetId=${chat.id}`);
          if (res.data.code === 0) {
              const history: Message[] = res.data.data.map((m: any) => ({
                  senderId: m.senderId,
                  receiverId: chat.type === 'PRIVATE' ? (m.senderId === user?.id ? chat.id : user?.id) : undefined,
                  groupId: chat.type === 'GROUP' ? chat.id : undefined,
                  scope: chat.type,
                  content: m.content,
                  timestamp: new Date(m.createdAt).getTime(),
                  // For history, senderName might need to be fetched or stored. 
                  // Simplification: if it's me, use my nickname. If friend, use friend's nickname (if available).
                  // In a real app, message should include sender snapshot or join user table.
                  senderName: m.senderId === user?.id ? user?.nickname : (chat.type === 'PRIVATE' ? friends.find(f => f.id === m.senderId)?.nickname : 'User ' + m.senderId)
              }));
              
              const key = `${chat.type}_${chat.id}`;
              setMessages(prev => ({
                  ...prev,
                  [key]: history
              }));
          }
      } catch (e) {
          console.error("Failed to fetch history", e);
      }
  };

  useEffect(() => {
    if (scrollViewport.current) {
      scrollViewport.current.scrollTo({ top: scrollViewport.current.scrollHeight, behavior: 'smooth' });
    }
  }, [messages, selectedChat]);

  const fetchFriends = async () => {
    try {
      const res = await axios.get('/api/friend/list');
      if (res.data.code === 0) setFriends(res.data.data);
    } catch (e) { console.error(e); }
  };

  const fetchGroups = async () => {
    try {
      const res = await axios.get('/api/group/list');
      if (res.data.code === 0) setGroups(res.data.data);
    } catch (e) { console.error(e); }
  };

  const fetchRequests = async () => {
    try {
      const res = await axios.get('/api/friend/requests');
      if (res.data.code === 0) setRequests(res.data.data);
    } catch (e) { console.error(e); }
  };

  const connectWebSocket = () => {
    // If we already have an active connection, don't create another one
    if (wsRef.current && wsRef.current.readyState === WebSocket.OPEN) {
        return wsRef.current;
    }

    const ws = new WebSocket('ws://' + window.location.host + '/ws');
    wsRef.current = ws;
    
    ws.onopen = () => {
      console.log('Connected to WebSocket');
    };

    ws.onmessage = (event) => {
      const data = JSON.parse(event.data);
      if (data.type === 'FRIEND_REQUEST') {
          fetchRequests();
      } else if (data.senderId) {
        // Received a message
        const scope = data.scope || 'PRIVATE';
        let key = '';
        
        if (scope === 'GROUP') {
            key = `GROUP_${data.groupId}`;
        } else {
            // Private chat: if I am sender, key is receiver. If I am receiver, key is sender.
            // CAUTION: This logic assumes 'user' is stable or we don't care if it's stale.
            // Ideally use user.id from a ref if user changes.
            const userId = useAuthStore.getState().user?.id;
            const otherId = data.senderId === userId ? data.receiverId : data.senderId;
            key = `PRIVATE_${otherId}`;
        }

        const msg: Message = {
          senderId: data.senderId,
          receiverId: data.receiverId,
          groupId: data.groupId,
          scope: scope,
          content: data.content,
          senderName: data.senderName,
          timestamp: Date.now(),
        };
        
        setMessages((prev) => {
          const list = prev[key] || [];
          // Avoid duplicates if message with same timestamp/content comes (though timestamp differs)
          // Simple dedup based on index or content+timestamp could be added if needed
          return { ...prev, [key]: [...list, msg] };
        });
      }
    };

    ws.onclose = () => {
       console.log("WebSocket disconnected");
    };

    setSocket(ws);
    return ws;
  };

  const sendMessage = () => {
    if (!selectedChat || !inputValue.trim() || !socket) return;

    const msg: any = {
      type: 'CHAT',
      content: inputValue,
      scope: selectedChat.type
    };

    if (selectedChat.type === 'PRIVATE') {
        msg.receiverId = selectedChat.id;
    } else {
        msg.groupId = selectedChat.id;
    }

    socket.send(JSON.stringify(msg));

    // Optimistic update
    const myMsg: Message = {
      senderId: user!.id,
      receiverId: selectedChat.type === 'PRIVATE' ? selectedChat.id : undefined,
      groupId: selectedChat.type === 'GROUP' ? selectedChat.id : undefined,
      scope: selectedChat.type,
      content: inputValue,
      timestamp: Date.now(),
      senderName: user?.nickname
    };

    const key = `${selectedChat.type}_${selectedChat.id}`;

    setMessages((prev) => {
      const list = prev[key] || [];
      return { ...prev, [key]: [...list, myMsg] };
    });

    setInputValue('');
  };

  const handleCreateGroup = async () => {
      if (selectedGroupMembers.length < 2) {
          alert("Please select at least 2 friends to create a group (Total 3 members including you).");
          return;
      }
      try {
          const payload = { 
              name: newGroupName, 
              description: newGroupDesc,
              initialMemberIds: selectedGroupMembers.map(id => parseInt(id, 10))
          };
          console.log("Sending create group payload:", payload);
          const res = await axios.post('/api/group/create', payload);
          if (res.data.code === 0) {
              setCreateGroupOpen(false);
              setNewGroupName('');
              setNewGroupDesc('');
              setSelectedGroupMembers([]);
              fetchGroups();
              alert('Group created!');
          } else {
              alert(res.data.message);
          }
      } catch (e: any) {
          console.error("Create group error:", e);
          alert('Error creating group: ' + (e.response?.data?.message || e.message));
      }
  };

  const handleSearchUser = async () => {
    try {
      const res = await axios.get(`/api/user/search?id=${searchId}`);
      if (res.data.code === 0) {
        setSearchResult(res.data.data);
      } else {
        setSearchResult(null);
        alert('User not found');
      }
    } catch (e) {
      setSearchResult(null);
      alert('Error searching user');
    }
  };

  const sendFriendRequest = async () => {
    if (!searchResult) return;
    try {
      const res = await axios.post('/api/friend/request', { receiverId: searchResult.id });
      if (res.data.code === 0) {
        alert('Request sent!');
        setAddFriendOpen(false);
      } else {
        alert(res.data.message);
      }
    } catch (e) {
      alert('Error sending request');
    }
  };

  const handleRequest = async (requestId: number, action: 'ACCEPT' | 'REJECT') => {
    try {
      const res = await axios.post('/api/friend/request/handle', { requestId, action });
      if (res.data.code === 0) {
        fetchRequests();
        if (action === 'ACCEPT') fetchFriends();
      }
    } catch (e) {
      console.error(e);
    }
  };

  const handleLogout = async () => {
    await axios.post('/api/auth/logout');
    logout();
    navigate('/login');
  };

  const getChatKey = () => selectedChat ? `${selectedChat.type}_${selectedChat.id}` : '';

  return (
    <div style={{ display: 'flex', height: '100vh', overflow: 'hidden' }}>
      {/* Sidebar */}
      <div style={{ width: 300, borderRight: '1px solid #eee', display: 'flex', flexDirection: 'column' }}>
        <div style={{ padding: 20, borderBottom: '1px solid #eee', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <Group>
                <UnstyledButton onClick={() => navigate('/profile')}>
                    <Avatar color="blue" radius="xl" src={user?.avatarUrl}>{user?.nickname?.charAt(0)}</Avatar>
                </UnstyledButton>
                <div>
                    <Text fw={500}>{user?.nickname}</Text>
                    <Text size="xs" c="dimmed">ID: {user?.id}</Text>
                </div>
            </Group>
            <Group gap="xs">
                <ActionIcon variant="light" onClick={() => navigate('/profile')} title="Edit Profile"><IconUserCircle size={18}/></ActionIcon>
                <ActionIcon variant="light" onClick={handleLogout} title="Logout"><IconLogout size={18}/></ActionIcon>
            </Group>
        </div>
        
        <Tabs value={activeTab} onChange={setActiveTab} style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
            <Tabs.List grow>
                <Tabs.Tab value="friends">Friends</Tabs.Tab>
                <Tabs.Tab value="groups">Groups</Tabs.Tab>
                <Tabs.Tab value="requests" rightSection={requests.length > 0 ? <Badge size="xs" circle>{requests.length}</Badge> : null}>Requests</Tabs.Tab>
            </Tabs.List>

            <Tabs.Panel value="friends" style={{ flex: 1, overflow: 'hidden' }}>
                <ScrollArea h="100%">
                    <div style={{ padding: 10 }}>
                        <Button fullWidth leftSection={<IconUserPlus size={16} />} variant="light" mb="md" onClick={() => setAddFriendOpen(true)}>Add Friend</Button>
                        {friends.map(friend => (
                            <UnstyledButton
                                key={friend.id}
                                style={{
                                    display: 'block',
                                    width: '100%',
                                    padding: 10,
                                    borderRadius: 4,
                                    backgroundColor: (selectedChat?.type === 'PRIVATE' && selectedChat.id === friend.id) ? '#f0f0f0' : 'transparent',
                                }}
                                onClick={() => setSelectedChat({ type: 'PRIVATE', id: friend.id, name: friend.nickname, avatarUrl: friend.avatarUrl })}
                            >
                                <Group>
                                    <Avatar radius="xl" src={friend.avatarUrl}>{friend.nickname.charAt(0)}</Avatar>
                                    <div>
                                        <Text>{friend.nickname}</Text>
                                        <Text size="xs" c="dimmed">ID: {friend.id}</Text>
                                    </div>
                                </Group>
                            </UnstyledButton>
                        ))}
                    </div>
                </ScrollArea>
            </Tabs.Panel>

            <Tabs.Panel value="groups" style={{ flex: 1, overflow: 'hidden' }}>
                 <ScrollArea h="100%">
                    <div style={{ padding: 10 }}>
                        <Button fullWidth leftSection={<IconPlus size={16} />} variant="light" mb="md" onClick={() => setCreateGroupOpen(true)}>Create Group</Button>
                        {groups.map(group => (
                            <UnstyledButton
                                key={group.id}
                                style={{
                                    display: 'block',
                                    width: '100%',
                                    padding: 10,
                                    borderRadius: 4,
                                    backgroundColor: (selectedChat?.type === 'GROUP' && selectedChat.id === group.id) ? '#f0f0f0' : 'transparent',
                                }}
                                onClick={() => setSelectedChat({ type: 'GROUP', id: group.id, name: group.name })}
                            >
                                <Group>
                                    <Avatar radius="xl" color="orange"><IconUsersGroup size={20} /></Avatar>
                                    <Box style={{ flex: 1 }}>
                                        <Text>{group.name}</Text>
                                        <Text size="xs" c="dimmed" truncate>{group.description}</Text>
                                    </Box>
                                </Group>
                            </UnstyledButton>
                        ))}
                    </div>
                </ScrollArea>
            </Tabs.Panel>

            <Tabs.Panel value="requests">
                <ScrollArea h="100%">
                    <Stack gap="xs" p="md">
                        {requests.map(req => (
                            <div key={req.id} style={{ padding: 10, border: '1px solid #eee', borderRadius: 4 }}>
                                <Text size="sm" fw={500}>{req.senderNickname} (ID: {req.senderId})</Text>
                                <Group mt="xs">
                                    <Button size="xs" color="green" onClick={() => handleRequest(req.id, 'ACCEPT')}><IconCheck size={14}/></Button>
                                    <Button size="xs" color="red" variant="outline" onClick={() => handleRequest(req.id, 'REJECT')}><IconX size={14}/></Button>
                                </Group>
                            </div>
                        ))}
                        {requests.length === 0 && <Text c="dimmed" ta="center" size="sm">No pending requests</Text>}
                    </Stack>
                </ScrollArea>
            </Tabs.Panel>
        </Tabs>
      </div>

      {/* Main Chat Area */}
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', backgroundColor: '#f8f9fa' }}>
        {selectedChat ? (
            <>
                <div style={{ padding: 20, borderBottom: '1px solid #eee', backgroundColor: 'white' }}>
                    <Group>
                        {selectedChat.type === 'PRIVATE' ? 
                            <Avatar radius="xl" size="md" src={selectedChat.avatarUrl}>{selectedChat.name.charAt(0)}</Avatar> :
                            <Avatar radius="xl" size="md" color="orange"><IconUsersGroup size={20} /></Avatar>
                        }
                        <div>
                            <Text fw={600} size="lg">{selectedChat.name}</Text>
                            {selectedChat.type === 'GROUP' && <Text size="xs" c="dimmed">Group Chat</Text>}
                            {selectedChat.type === 'PRIVATE' && <Text size="xs" c="dimmed">ID: {selectedChat.id}</Text>}
                        </div>
                    </Group>
                </div>

                <ScrollArea style={{ flex: 1 }} viewportRef={scrollViewport}>
                    <div style={{ padding: 20 }}>
                        {(messages[getChatKey()] || []).map((msg, i) => {
                            const isMe = msg.senderId === user?.id;
                            return (
                                <div key={i} style={{ display: 'flex', justifyContent: isMe ? 'flex-end' : 'flex-start', marginBottom: 10 }}>
                                    <div style={{ display: 'flex', flexDirection: 'column', alignItems: isMe ? 'flex-end' : 'flex-start', maxWidth: '70%' }}>
                                        {!isMe && selectedChat.type === 'GROUP' && (
                                            <Text size="xs" c="dimmed" mb={2} ml={2}>{msg.senderName}</Text>
                                        )}
                                        <div style={{
                                            padding: '8px 12px',
                                            borderRadius: 8,
                                            backgroundColor: isMe ? '#228be6' : 'white',
                                            color: isMe ? 'white' : 'black',
                                            boxShadow: '0 1px 2px rgba(0,0,0,0.1)'
                                        }}>
                                            <Text size="sm">{msg.content}</Text>
                                        </div>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                </ScrollArea>

                <div style={{ padding: 20, backgroundColor: 'white', borderTop: '1px solid #eee' }}>
                    <Group>
                        <TextInput
                            style={{ flex: 1 }}
                            placeholder="Type a message..."
                            value={inputValue}
                            onChange={(e) => setInputValue(e.target.value)}
                            onKeyDown={(e) => e.key === 'Enter' && sendMessage()}
                        />
                        <ActionIcon size="lg" color="blue" variant="filled" onClick={sendMessage}>
                            <IconSend size={20} />
                        </ActionIcon>
                    </Group>
                </div>
            </>
        ) : (
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '100%' }}>
                <Text c="dimmed">Select a friend or group to start chatting</Text>
            </div>
        )}
      </div>

      <Modal opened={addFriendOpen} onClose={() => {setAddFriendOpen(false); setSearchResult(null); setSearchId('')}} title="Add Friend">
          <Group>
              <TextInput placeholder="Enter User ID" style={{ flex: 1 }} value={searchId} onChange={(e) => setSearchId(e.target.value)} />
              <Button onClick={handleSearchUser}>Search</Button>
          </Group>
          {searchResult && (
              <div style={{ marginTop: 20, padding: 10, border: '1px solid #eee', borderRadius: 4 }}>
                  <Group justify="space-between">
                      <Group>
                          <Avatar>{searchResult.nickname.charAt(0)}</Avatar>
                          <div>
                              <Text fw={500}>{searchResult.nickname}</Text>
                              <Text size="xs" c="dimmed">@{searchResult.username}</Text>
                          </div>
                      </Group>
                      <Button size="xs" onClick={sendFriendRequest}>Add</Button>
                  </Group>
              </div>
          )}
      </Modal>

      <Modal opened={createGroupOpen} onClose={() => setCreateGroupOpen(false)} title="Create Group">
          <Stack>
              <TextInput label="Group Name" placeholder="My Awesome Group" required value={newGroupName} onChange={(e) => setNewGroupName(e.target.value)} />
              <TextInput label="Description" placeholder="What's this group about?" value={newGroupDesc} onChange={(e) => setNewGroupDesc(e.target.value)} />
              <MultiSelect
                label="Invite Friends"
                placeholder="Select friends"
                data={friends.map(f => ({ value: f.id.toString(), label: f.nickname }))}
                value={selectedGroupMembers}
                onChange={setSelectedGroupMembers}
                required
                error={selectedGroupMembers.length < 2 && selectedGroupMembers.length > 0 ? "Select at least 2 friends" : null}
              />
              <Text size="xs" c="dimmed">You must select at least 2 friends to create a group.</Text>
              <Button onClick={handleCreateGroup}>Create</Button>
          </Stack>
      </Modal>
    </div>
  );
}
