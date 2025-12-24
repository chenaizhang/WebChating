import { Container, Paper, Title, TextInput, Button, Select, Avatar, Group, Stack } from '@mantine/core';
import { useForm } from '@mantine/form';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { useAuthStore } from '../store/authStore';
import { IconArrowLeft } from '@tabler/icons-react';

export function Profile() {
  const navigate = useNavigate();
  const { user, login } = useAuthStore();

  const form = useForm({
    initialValues: {
      nickname: user?.nickname || '',
      gender: user?.gender || 'UNKNOWN',
      avatarUrl: user?.avatarUrl || '',
    },
    validate: {
      nickname: (value) => (value.length < 1 ? 'Nickname is required' : null),
    },
  });

  const handleSubmit = async (values: typeof form.values) => {
    try {
      const response = await axios.post('/api/user/update', values);
      if (response.data.code === 0) {
        login(response.data.data); // Update store with new user data
        alert('Profile updated successfully!');
      } else {
        alert(response.data.message);
      }
    } catch (error: any) {
      alert(error.message);
    }
  };

  return (
    <Container size={420} my={40}>
      <Button variant="subtle" leftSection={<IconArrowLeft size={16} />} onClick={() => navigate('/chat')} mb="md">
        Back to Chat
      </Button>
      <Title ta="center" mb="xl">Edit Profile</Title>
      <Paper withBorder shadow="md" p={30} radius="md">
        <Group justify="center" mb="lg">
            <Avatar size={80} radius="xl" src={form.values.avatarUrl} color="blue">
                {form.values.nickname?.charAt(0)}
            </Avatar>
        </Group>
        <form onSubmit={form.onSubmit(handleSubmit)}>
          <Stack>
            <TextInput label="Nickname" placeholder="Your nickname" required {...form.getInputProps('nickname')} />
            <Select
                label="Gender"
                placeholder="Select gender"
                data={['MALE', 'FEMALE', 'UNKNOWN']}
                {...form.getInputProps('gender')}
            />
            <TextInput label="Avatar URL" placeholder="https://example.com/avatar.png" {...form.getInputProps('avatarUrl')} />
            <Button fullWidth mt="xl" type="submit">
                Save Changes
            </Button>
          </Stack>
        </form>
      </Paper>
    </Container>
  );
}
