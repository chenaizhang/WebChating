import { Container, Paper, Title, TextInput, PasswordInput, Button, Anchor, Text, Group, Select } from '@mantine/core';
import { useForm } from '@mantine/form';
import { useNavigate } from 'react-router-dom';
import axios from 'axios';
import { notifications } from '@mantine/notifications';

export function Register() {
  const navigate = useNavigate();
  const form = useForm({
    initialValues: {
      username: '',
      password: '',
      nickname: '',
      gender: 'UNKNOWN',
    },
    validate: {
      username: (value) => (value.length < 3 ? 'Username must be at least 3 characters' : null),
      password: (value) => (value.length < 6 ? 'Password must be at least 6 characters' : null),
      nickname: (value) => (value.length < 1 ? 'Nickname is required' : null),
    },
  });

  const handleSubmit = async (values: typeof form.values) => {
    try {
      const response = await axios.post('/api/auth/register', values);
      if (response.data.code === 0) {
        // notifications.show({ title: 'Success', message: 'Registration successful', color: 'green' });
        navigate('/login');
      } else {
        // notifications.show({ title: 'Error', message: response.data.message, color: 'red' });
        alert(response.data.message);
      }
    } catch (error: any) {
      // notifications.show({ title: 'Error', message: error.message, color: 'red' });
      alert(error.message);
    }
  };

  return (
    <Container size={420} my={40}>
      <Title ta="center">Create an account</Title>
      <Paper withBorder shadow="md" p={30} mt={30} radius="md">
        <form onSubmit={form.onSubmit(handleSubmit)}>
          <TextInput label="Username" placeholder="Your username" required {...form.getInputProps('username')} />
          <PasswordInput label="Password" placeholder="Your password" required mt="md" {...form.getInputProps('password')} />
          <TextInput label="Nickname" placeholder="Your nickname" required mt="md" {...form.getInputProps('nickname')} />
          <Select
            label="Gender"
            placeholder="Select gender"
            data={['MALE', 'FEMALE', 'UNKNOWN']}
            mt="md"
            {...form.getInputProps('gender')}
          />
          <Button fullWidth mt="xl" type="submit">
            Register
          </Button>
        </form>
        <Text c="dimmed" size="sm" ta="center" mt={5}>
          Already have an account?{' '}
          <Anchor size="sm" component="button" onClick={() => navigate('/login')}>
            Login
          </Anchor>
        </Text>
      </Paper>
    </Container>
  );
}
